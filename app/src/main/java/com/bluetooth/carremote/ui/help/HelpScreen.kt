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
import androidx.compose.material.icons.filled.AttachFile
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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
            HelpRow(HelpItem("放大镜", "按设备名 / MAC / 别名搜索", Icons.Filled.Search))
            HelpRow(HelpItem("星标", "收藏 / 取消收藏设备，收藏设备优先显示", Icons.Filled.Star))
            HelpRow(HelpItem("空心星", "未收藏设备", Icons.Filled.StarBorder))
            HelpRow(HelpItem("铅笔", "设置设备别名（长按星标旁按钮）", Icons.Filled.Edit))
            HelpRow(HelpItem("服务端", "本机作为 SPP 服务端等待客户端连入", symbol = "S"))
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
            HelpRow(HelpItem("十六进制", "十六进制显示/发送；把文字按当前中文编码转换为字节显示", symbol = "HEX"))
            HelpRow(HelpItem("放大镜", "按关键词过滤日志", Icons.Filled.Search))
            HelpRow(HelpItem("保存", "把日志保存为 txt 并分享", Icons.Filled.Save))
            HelpRow(HelpItem("图表", "实时波形：解析接收数值并绘制多通道曲线", Icons.Filled.ShowChart))
            HelpRow(HelpItem("回形针", "读取本地文件并按原始字节发送", Icons.Filled.AttachFile))
            HelpRow(HelpItem("自定义循环", "设置间隔与次数后重复发送输入内容", symbol = "↻"))
            HelpRow(HelpItem("脚本", "每行一条指令，按顺序间隔发送", symbol = "≡"))
            HelpRow(HelpItem("CRC", "计算输入框内容的 CRC32 并追加", symbol = "#"))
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
            HelpRow(HelpItem("导出配置", "复制全部遥控配置为 JSON", Icons.Filled.Share))
            HelpRow(HelpItem("导入配置", "从剪贴板粘贴配置 JSON", Icons.Filled.ContentCopy))
            HelpRow(HelpItem("管理 / 完成", "进入或退出批量管理模式", Icons.Filled.Delete))
            HelpRow(HelpItem("全选 / 勾选框", "管理中全选或逐个选择配置，确认后可批量删除", symbol = "✓"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "设置页") {
            HelpRow(HelpItem("铅笔", "重命名宏", Icons.Filled.Edit))
            HelpRow(HelpItem("三横线", "编辑宏步骤的延时与指令", Icons.Filled.Menu))
            HelpRow(HelpItem("垃圾桶", "删除宏", Icons.Filled.Delete))
            HelpRow(HelpItem("MTU", "BLE MTU 协商字节数", symbol = "M"))
            HelpRow(HelpItem("UUID", "自定义 BLE 服务与特征 UUID", symbol = "U"))
            HelpRow(HelpItem("语言", "界面语言：跟随系统 / 中文 / English", symbol = "文"))
            HelpRow(HelpItem("通知", "后台保活通知，降低连接被回收概率", Icons.Filled.Settings))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = "FAQ / 排错") {
            HelpRow(HelpItem("搜不到设备", "确认模块已上电并处于可发现模式；Android 11 以下需定位权限，12+ 需附近设备权限", symbol = "?"))
            HelpRow(HelpItem("连接后立即断开", "检查模块供电与波特率；打开自动重连可尝试恢复", symbol = "?"))
            HelpRow(HelpItem("中文乱码", "设置页切换 UTF-8 / GBK，确保手机与模块两端编码一致", symbol = "?"))
            HelpRow(HelpItem("HEX 发送失败", "输入需为偶数个十六进制字符，支持空格、逗号与 0x 前缀", symbol = "?"))
            HelpRow(HelpItem("BLE 写入无反应", "确认自定义 UUID 正确，或关闭自定义 UUID 让应用自动识别", symbol = "?"))
            HelpRow(HelpItem("后台断连", "开启后台保活通知并关闭电池优化；物理干扰与距离也会影响", symbol = "?"))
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
                val symbol = item.symbol ?: ""
                val size = when {
                    symbol.length > 2 -> 10.sp
                    symbol.length > 1 -> 12.sp
                    else -> 16.sp
                }
                Text(
                    symbol,
                    color = accent,
                    fontSize = size,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color(0xFFE0E0E0), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(item.desc, color = Color(0xFF888888), fontSize = 11.sp)
        }
    }
}
