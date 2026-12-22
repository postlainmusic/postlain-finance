# POSTLAIN Finance 1.0 trên Android

## Chuyển từ bản thử 0.2

Bản 1.0 dùng mã ứng dụng com.postlain.finance.family và khóa ký riêng. Có thể cài cùng lúc với bản thử. Trước khi chuyển, mở 0.2 khi có mạng, làm mới và đảm bảo không còn khoản chờ gửi. Giữ bản cũ đến khi kiểm tra số dư và các giao dịch gần đây trên máy mới. Máy đã kích hoạt dùng lại vai trò và mật khẩu cũ. Mã một lần chỉ dành cho tài khoản chưa kích hoạt. Chưa có khôi phục mật khẩu trong ứng dụng.

## Ghi nhanh

- Giữ màn hình chính, thêm widget Finance · Ghi nhanh. Kéo cao để mở thêm nút Ăn uống và Đi lại. Widget chỉ mở đúng mẫu nhập, không hiển thị số tiền ngoài màn hình khóa.
- Có thể ghim ô Ghi chi trong bảng Cài đặt nhanh hoặc giữ biểu tượng ứng dụng để mở Thu và Chi.
- Chọn Nhập chữ cho các mẫu “Cơm trưa 45k”, “tiền nhà 4tr5”, “đổ xăng 70k riêng” hoặc phép tính “50000+30000-10000”. Kiểm tra số tiền quy đổi và phạm vi trước khi lưu. Chế độ × 1.000 áp dụng cho số nguyên nhập trực tiếp.
- Nhấn một giao dịch để ghi lại, ghim chi nhanh, sửa hoặc xóa. Chọn Đã xóa để khôi phục. Các giao dịch mới khi offline được đưa vào hàng đợi. Chỉnh sửa, duyệt và xóa cần mạng.
- Quét hóa đơn nhận ảnh qua bộ chọn hoặc Chia sẻ của Android. OCR chỉ đề xuất một số tiền, có thể nhận nhầm mã đơn hoặc giá khác. Phần giọng nói dùng dịch vụ nhận diện có trên máy.

## Phạm vi dữ liệu

- Thông báo ngân hàng mặc định tắt. Nếu cần, bật trong Cá nhân và cấp quyền đọc thông báo. Android cho phép truy cập rộng. Ứng dụng lọc theo danh sách gói và mẫu số tiền có chiều tăng giảm. Không tự hạch toán. Kiểm tra thủ công các khoản trùng. Tắt trong ứng dụng để xóa gợi ý và thu hồi quyền trong Android nếu ngưng dùng.
- Ví dùng số dư đầu cộng biến động của các giao dịch được ghi với đúng tên. Lương chốt ở Kế hoạch không tự phân phối vào ví. Hóa đơn và mục tiêu ở Ví và quỹ là danh sách theo dõi riêng. Muốn dành ngân sách, nhập chúng trong phương án chia tiền. Đánh dấu xong không tự tạo giao dịch.
- Báo cáo CSV chỉ xuất các giao dịch đang lọc. Tệp xuất không mã hóa. Hãy tự chọn nơi lưu riêng tư.
- Chọn Cá nhân để đổi mật khẩu, màu nền, hoặc thu hồi các phiên đăng nhập khác của tài khoản mình. Khi đăng xuất, gửi hết hàng đợi trước.

## Build

Workflow android.yml kiểm tra phần thay đổi, chạy Node 24, kiểm thử API 34 trên dữ liệu giả và xuất APK chưa ký. Chỉ phân phối APK sau khi ký với khóa release bên ngoài CI và xác minh chữ ký. Không đưa khóa hoặc thông tin kích hoạt vào Git.

