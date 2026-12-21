# POSTLAIN Finance · Backend v1

Một Worker, một D1. Android hiện vẫn dùng dữ liệu minh họa. Không nhập thông tin ngân hàng, OTP hoặc dữ liệu thật vào repo, log hay bộ test.

## Dịch vụ

- https://postlain-finance.postlain-music.workers.dev/health kiểm tra đường tới D1.
- Chạy `node backend/qualify.mjs` bằng Node 24 ở thư mục gốc. SQLite trong bộ nhớ, không cần cài package.
- `node backend/qualify.mjs --live` tạo ba danh tính ngẫu nhiên và một hộ thử nghiệm trên API đang chạy. Chỉ dùng dữ liệu tổng hợp. Mỗi lần chạy tạo dữ liệu độc lập. CI thử local và live sau thay đổi backend. CI không tự triển khai Worker.
- Để triển khai lại, chạy schema.sql trên D1 postlain-finance, tải worker.mjs dưới dạng ES module, compatibility_date 2025-09-01. Gắn D1 tên DB và rate limit REGISTRATION (10 yêu cầu mỗi 60 giây theo IP, namespace 61225). Kiểm tra bindings và chạy lại test live. Schema khởi tạo không xóa dữ liệu.

## Hợp đồng Android

Mọi request ngoài health gửi Authorization Bearer với khóa 32 byte ngẫu nhiên dạng 64 ký tự hex thường. Client tạo bằng bộ sinh ngẫu nhiên bảo mật, lưu bằng Android Keystore và không đính kèm URL. Server chỉ lưu băm. Mỗi người dùng một khóa riêng. Không có đặt lại khóa qua email. Mất khóa mà không có bản sao thì không thể khôi phục danh tính trong v1.

| Phương thức | Đường dẫn | Nội dung |
| --- | --- | --- |
| POST | /register | JSON rỗng {}, tạo hoặc lấy uid theo khóa |
| POST | /rotate | key mới, đổi khóa khi còn khóa cũ |
| POST | /family | {} tạo hộ, người tạo là A |
| POST | /invite | {} lấy code mới hiệu lực 15 phút, thay mã cũ |
| POST | /join | code, thành viên B dùng một lần |
| GET | /sync?shared=0&personal=0 | Snapshot và các thay đổi sau hai phiên bản đã nhận |
| POST | /write | Gửi lệnh theo bảng dưới |

Mở app, kéo làm mới hoặc sau thao tác ghi đều gọi sync. Lưu snapshot và versions cùng lúc. Outbox offline cần giữ nguyên request đến khi được xác nhận. Mỗi lệnh ghi có scope shared hoặc personal, base bằng versions của scope đó, nonce UUID mới và op. Gửi lại nguyên JSON khi mất phản hồi. Khi gặp 409 refresh_required, tải lại và so sánh trước khi xác nhận lại. Không tự ghi đè chỉnh sửa khác. Các lệnh salary, plan, approve chỉ dùng shared.

| op | Trường |
| --- | --- |
| salary | date YYYY-MM-DD theo Việt Nam, value VND thực nhận. Mỗi người sửa lương của mình cho kỳ đang chờ. Nhập 0 nếu không có lương |
| plan | Để trống items để lấy đề xuất. Hoặc gửi items, mode income, equal, custom (bps của A), fixed (a là số tiền A góp) |
| approve | Cả hai phải duyệt cùng bản. Nếu gap dương, mỗi người phải gửi acceptGap true |
| put | kind income/expense/transfer, value nguyên dương, date, category, account, note tùy chọn. Chuyển nội bộ thêm to. Sửa bằng id, gửi đủ trường. Khoản trả nợ có thể thêm principal là phần gốc |
| delete | id giao dịch của mình. Lịch sử cũ vẫn còn để kiểm toán |
| match | Dữ liệu như put thêm source BANK/MOMO/IMPORT và externalId. Đối chiếu ngày lệch tối đa một ngày, cùng số tiền, ví và loại |

Giao dịch thủ công có source MANUAL. Khi xác nhận đối chiếu dùng put với confirm true và id dòng cũ, chỉ dùng distinct true nếu thực sự là giao dịch khác. Không có truy cập tự động vào ngân hàng. Tiền thưởng và freelance dùng income. Lương đã gửi qua salary không nhập lại qua put.

## Dòng tiền

Hai lần nhập lương hợp lệ tạo đề xuất. Ngày mở là ngày nhận sau, kể cả khi duyệt muộn. Ngày mở thuộc kỳ mới, ngày kết thúc không thuộc kỳ cũ. Lịch tiếp theo dự kiến theo ngày nhận gần nhất, giới hạn theo ngày cuối tháng. Các giao dịch cập nhật lại báo cáo theo ngày phát sinh. Trước kỳ đầu, số thu trừ chi chung chuyển thành số dư đầu kỳ. Lương, mức phân chia và khoản riêng được cấp theo kế hoạch là thông tin chung. Chi tiết các bút toán personal và số dư cá nhân sau khi chi chỉ trả cho chủ sở hữu.

Một item gồm name trùng category, type, value. Tùy chọn repeat (mặc định true), due, target, saved (số dư đầu kỳ), extra (trả thêm), aprBps, outstanding (dư nợ). Các loại gồm bill, essential, debt, reserve, goal, investment và budget. Ví dụ lệnh sau khi hai người nhập lương lần đầu:

~~~json
{
  "op":"plan","scope":"shared","base":2,"nonce":"demo-unique-1","mode":"income",
  "items":[
    {"name":"Nhà","type":"bill","value":10000000},
    {"name":"Ăn","type":"budget","value":4000000},
    {"name":"Dự phòng","type":"reserve","value":6000000,"target":30000000}
  ]
}
~~~

- Dashboard đọc reports cuối, pending, suggestion và draft. Hạn mức dựa trên dòng tiền chung. Tài khoản hiển thị biến động thuần do các bút toán, không xác nhận số dư ngân hàng. Chuyển giữa hai ví cùng phạm vi không tạo thu/chi.
- Khoản dự phòng, mục tiêu và đầu tư là phân bổ kế hoạch. Khi chốt kỳ, phần phân bổ tách khỏi tiền khả dụng. Đề xuất kỳ sau giả định đã dành đủ khoản đó, cần đối chiếu saved, hóa đơn còn nợ và ngày đến hạn trước khi duyệt. Không có chuyển tiền thực.
- Forecast ngoại suy chi linh hoạt theo ngày. Hạn mức về 0 nếu đã đến ngày lương dự kiến mà chưa mở kỳ mới. Runway tính theo số kỳ thiết yếu. Điểm sức khỏe là tỷ lệ tiêu chí đạt trên các tiêu chí có dữ liệu. Ngưỡng cảnh báo là quy tắc sản phẩm, không phải dự báo chắc chắn. plannedSavingsBps đo kế hoạch, không phải lợi nhuận hoặc tiền gửi đã xác minh.
- Máy chủ lưu sự kiện bất biến theo hai luồng mà người gọi được đọc. Báo cáo, trạng thái kỳ và cảnh báo được tính lại khi đồng bộ. Mỗi luồng có giới hạn 8.000 sự kiện v1. Cần bổ sung snapshot, lưu trữ dài hạn và kiểm thử tải trước khi mở rộng. Chưa có mã hóa đầu cuối, đăng nhập Google, xác minh thiết bị thật hoặc khôi phục khóa. Chưa đủ điều kiện dùng làm sổ tài chính duy nhất.
