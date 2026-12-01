package com.bluetooth.carremote.ui.help

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.bluetooth.carremote.ui.common.SectionCard

private data class HelpItem(
    val name: String,
    val desc: String,
    val icon: ImageVector? = null,
    val symbol: String? = null,
)

private val accent = Color(0xFF3DDC84)

@Composable
fun HelpScreen(nav: NavController) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, null, tint = Color(0xFFCCCCCC))
            }
            Text("帮助 · 图标说明", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        SectionCard(title = "通用 / 顶部栏") {
            HelpRow(HelpItem("齿轮", "设置入口；主页、调试页、遥控器页右上角均有", Icons.Filled.Settings))
            HelpRow(HelpItem("返回箭头", "返回上一页或退出当前遥控配置", Icons.Filled.ArrowBack))
            HelpRow(HelpItem("›", "可点击进入下一级页面", symbol = "›"))
            HelpRow(HelpItem("● 绿 / 黄 / 红 / 灰", "连接状态：已连接 / 连接中 / 连接失败 / 未连接，点击可进入蓝牙页", symbol = "●"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "底部导航 / 主页") {
            HelpRow(HelpItem("房子", "主页", Icons.Filled.Home))
            HelpRow(HelpItem("蓝牙", "蓝牙连接页", Icons.Filled.Bluetooth))
            HelpRow(HelpItem("终端", "串口调试页", Icons.Filled.Terminal))
            HelpRow(HelpItem("手柄", "遥控器页", Icons.Filled.SportsEsports))
            HelpRow(HelpItem("▶", "已录制的宏，点击立即执行", Icons.Filled.PlayArrow))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "蓝牙页") {
            HelpRow(HelpItem("蓝牙", "进入蓝牙连接页或表示蓝牙未开启", Icons.Filled.Bluetooth))
            HelpRow(HelpItem("雷达", "正在扫描附近设备", Icons.Filled.BluetoothSearching))
            HelpRow(HelpItem("刷新", "重新扫描设备", Icons.Filled.Refresh))
            HelpRow(HelpItem("×", "断开当前连接", Icons.Filled.Close))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "串口调试页") {
            HelpRow(HelpItem("↓", "自动滚动 / 跳到最新日志", Icons.Filled.VerticalAlignBottom))
            HelpRow(HelpItem("⋮", "更多操作（复制全部、分享、清空日志）", Icons.Filled.MoreVert))
            HelpRow(HelpItem("复制", "复制全部日志", Icons.Filled.ContentCopy))
            HelpRow(HelpItem("分享", "分享调试日志", Icons.Filled.Share))
            HelpRow(HelpItem("垃圾桶", "清空日志", Icons.Filled.Delete))
            HelpRow(HelpItem("+", "添加快捷指令", Icons.Filled.Add))
            HelpRow(HelpItem("发送", "发送输入框内容", Icons.Filled.Send))
            HelpRow(HelpItem("时钟", "历史命令", Icons.Filled.History))
            HelpRow(HelpItem("HEX", "十六进制显示/发送；把文字按当前中文编码转换为字节显示"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "遥控器页") {
            HelpRow(HelpItem("手柄", "遥控配置", Icons.Filled.SportsEsports))
            HelpRow(HelpItem("铅笔", "编辑配置或编辑布局", Icons.Filled.Edit))
            HelpRow(HelpItem("+", "新增配置或添加组件", Icons.Filled.Add))
            HelpRow(HelpItem("返回箭头", "退出遥控/编辑页", Icons.Filled.ArrowBack))
            HelpRow(HelpItem("红点", "宏录制中，旁边数字为已录制步数", Icons.Filled.FiberManualRecord))
            HelpRow(HelpItem("三横线", "打开组件列表菜单", Icons.Filled.Menu))
            HelpRow(HelpItem("垃圾桶", "删除组件", Icons.Filled.Delete))
            HelpRow(HelpItem("▶", "宏按钮：点击执行绑定宏"))
            HelpRow(HelpItem("关 / 开", "开关组件当前状态"))
            HelpRow(HelpItem("双圆点", "摇杆组件：外圈为活动范围，绿点为当前位置"))
            HelpRow(HelpItem("横/竖轨道", "拖动条（0→100）或回中摇杆（-100↔100），回中摇杆松手自动归零"))
            HelpRow(HelpItem("绿色描边", "编辑模式下当前选中的组件"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "设置页") {
            HelpRow(HelpItem("铅笔", "重命名宏", Icons.Filled.Edit))
            HelpRow(HelpItem("垃圾桶", "删除宏", Icons.Filled.Delete))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun HelpRow(item: HelpItem) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF242424)),
            contentAlignment = Alignment.Center,
        ) {
            if (item.icon != null) {
                Icon(item.icon, null, tint = accent, modifier = Modifier.size(18.dp))
            } else {
                Text(item.symbol ?: "", color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color(0xFFE0E0E0), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(item.desc, color = Color(0xFF888888), fontSize = 11.sp)
        }
    }
}
