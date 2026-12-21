package com.postlain.finance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

data class Tx(val title:String,val category:String,val amount:Long,val shared:Boolean)
enum class Tab { HOME, TRANSACTIONS, BUDGET, MORE }

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MaterialTheme(colorScheme=lightColorScheme()){ FinanceApp() } } }
}
fun money(v:Long)=NumberFormat.getNumberInstance(Locale("vi","VN")).format(v)+" ₫"

@Composable fun FinanceApp(){
 var tab by remember{mutableStateOf(Tab.HOME)}
 val txs=remember{mutableStateListOf(Tx("Siêu thị","Ăn uống",-428000,true),Tx("Grab","Di chuyển",-86000,false),Tx("Tiền nhà","Nhà cửa",-4500000,true),Tx("Lương","Thu nhập",20000000,false))}
 Scaffold(bottomBar={NavigationBar{listOf(Tab.HOME to "Tổng quan",Tab.TRANSACTIONS to "Giao dịch",Tab.BUDGET to "Ngân sách",Tab.MORE to "Khác").forEach{(t,n)->NavigationBarItem(selected=tab==t,onClick={tab=t},icon={Icon(when(t){Tab.HOME->Icons.Rounded.Home;Tab.TRANSACTIONS->Icons.Rounded.ReceiptLong;Tab.BUDGET->Icons.Rounded.PieChart;else->Icons.Rounded.MoreHoriz},null)},label={Text(n)})}}}){p->
  Box(Modifier.padding(p).fillMaxSize()){when(tab){Tab.HOME->Home(txs);Tab.TRANSACTIONS->Transactions(txs);Tab.BUDGET->Budget();Tab.MORE->More()}}
 }
}
@Composable fun Home(txs:List<Tx>){
 val sharedSpent=-txs.filter{it.shared&&it.amount<0}.sumOf{it.amount}
 LazyColumn(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  item{Text("Chào hai đứa 👋",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text("Tiền bạc rõ ràng, sống nhẹ đầu hơn.")}
  item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp)){Column(Modifier.padding(22.dp)){Text("Quỹ chung");Text(money(12840000),style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Text("Đã chi tháng này  "+money(sharedSpent))}}}
  item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){SmallCard("Của bạn",money(8250000),Modifier.weight(1f));SmallCard("Của người ấy",money(6900000),Modifier.weight(1f))}}
  item{Text("Giao dịch gần đây",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
  items(txs.take(4)){TxRow(it)}
 }
}
@Composable fun SmallCard(a:String,b:String,m:Modifier){Card(m,shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(16.dp)){Text(a);Text(b,fontWeight=FontWeight.Bold)}}}
@Composable fun TxRow(t:Tx){ListItem(headlineContent={Text(t.title,fontWeight=FontWeight.SemiBold)},supportingContent={Text(t.category+" • "+if(t.shared)"Chung" else "Riêng")},trailingContent={Text(money(t.amount),fontWeight=FontWeight.Bold)})}
@Composable fun Transactions(txs:MutableList<Tx>){
 var open by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxSize().padding(20.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text("Giao dịch",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));FilledIconButton(onClick={open=true}){Icon(Icons.Rounded.Add,null)}};LazyColumn{items(txs){TxRow(it)}}}
 if(open)AlertDialog(onDismissRequest={open=false},title={Text("Thêm nhanh")},text={Text("Thêm một giao dịch chung mẫu vào ledger.")},confirmButton={TextButton(onClick={txs.add(0,Tx("Chi tiêu mới","Khác",-100000,true));open=false}){Text("Thêm 100.000đ")}},dismissButton={TextButton(onClick={open=false}){Text("Hủy")}})
}
@Composable fun Budget(){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){Text("Ngân sách",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);BudgetRow("Ăn uống",2730000,4000000);BudgetRow("Nhà cửa",4500000,5000000);BudgetRow("Di chuyển",860000,1500000);Text("Quỹ mục tiêu",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);BudgetRow("Quỹ khẩn cấp",18000000,50000000);BudgetRow("Du lịch",6500000,20000000)}}
@Composable fun BudgetRow(n:String,used:Long,total:Long){Column{Row{Text(n,Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text(money(used)+" / "+money(total))};Spacer(Modifier.height(7.dp));LinearProgressIndicator(progress={used.toFloat()/total},modifier=Modifier.fillMaxWidth())}}
@Composable fun More(){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("Gia đình",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);ListItem(headlineContent={Text("Quy tắc đóng quỹ chung")},supportingContent={Text("Theo tỷ lệ thu nhập • 62,5% / 37,5%")},leadingContent={Icon(Icons.Rounded.Group,null)});ListItem(headlineContent={Text("Kết nối nguồn tiền")},supportingContent={Text("MoMo, ngân hàng, tiền mặt")},leadingContent={Icon(Icons.Rounded.AccountBalanceWallet,null)});ListItem(headlineContent={Text("Riêng tư")},supportingContent={Text("Tiền riêng chỉ chủ sở hữu nhìn thấy")},leadingContent={Icon(Icons.Rounded.Lock,null)})}}
