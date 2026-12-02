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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.SettingsRepo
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
    val language by SettingsRepo.language.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, null, tint = Color(0xFFCCCCCC))
            }
            Text(L10n.text("title_help", language), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        SectionCard(title = L10n.text("help_general", language)) {
            HelpRow(HelpItem(L10n.text("h1n", language), L10n.text("h1d", language), Icons.Filled.Settings))
            HelpRow(HelpItem(L10n.text("h2n", language), L10n.text("h2d", language), Icons.Filled.ArrowBack))
            HelpRow(HelpItem(L10n.text("h3n", language), L10n.text("h3d", language), symbol = "›"))
            HelpRow(HelpItem(L10n.text("h4n", language), L10n.text("h4d", language), symbol = "●"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_nav", language)) {
            HelpRow(HelpItem(L10n.text("h5n", language), L10n.text("h5d", language), Icons.Filled.Home))
            HelpRow(HelpItem(L10n.text("h6n", language), L10n.text("h6d", language), Icons.Filled.Bluetooth))
            HelpRow(HelpItem(L10n.text("h7n", language), L10n.text("h7d", language), Icons.Filled.Terminal))
            HelpRow(HelpItem(L10n.text("h8n", language), L10n.text("h8d", language), Icons.Filled.SportsEsports))
            HelpRow(HelpItem(L10n.text("h9n", language), L10n.text("h9d", language), Icons.Filled.PlayArrow))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_devices", language)) {
            HelpRow(HelpItem(L10n.text("h10n", language), L10n.text("h10d", language), Icons.Filled.Bluetooth))
            HelpRow(HelpItem(L10n.text("h11n", language), L10n.text("h11d", language), Icons.Filled.BluetoothSearching))
            HelpRow(HelpItem(L10n.text("h12n", language), L10n.text("h12d", language), Icons.Filled.Refresh))
            HelpRow(HelpItem(L10n.text("h13n", language), L10n.text("h13d", language), Icons.Filled.Search))
            HelpRow(HelpItem(L10n.text("h14n", language), L10n.text("h14d", language), Icons.Filled.Star))
            HelpRow(HelpItem(L10n.text("h15n", language), L10n.text("h15d", language), Icons.Filled.StarBorder))
            HelpRow(HelpItem(L10n.text("h16n", language), L10n.text("h16d", language), Icons.Filled.Edit))
            HelpRow(HelpItem(L10n.text("h17n", language), L10n.text("h17d", language), symbol = "S"))
            HelpRow(HelpItem(L10n.text("h18n", language), L10n.text("h18d", language), Icons.Filled.Close))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_debug", language)) {
            HelpRow(HelpItem(L10n.text("h19n", language), L10n.text("h19d", language), Icons.Filled.VerticalAlignBottom))
            HelpRow(HelpItem(L10n.text("h20n", language), L10n.text("h20d", language), Icons.Filled.MoreVert))
            HelpRow(HelpItem(L10n.text("h21n", language), L10n.text("h21d", language), Icons.Filled.ContentCopy))
            HelpRow(HelpItem(L10n.text("h22n", language), L10n.text("h22d", language), Icons.Filled.Share))
            HelpRow(HelpItem(L10n.text("h23n", language), L10n.text("h23d", language), Icons.Filled.Delete))
            HelpRow(HelpItem(L10n.text("h24n", language), L10n.text("h24d", language), Icons.Filled.Add))
            HelpRow(HelpItem(L10n.text("h25n", language), L10n.text("h25d", language), Icons.Filled.Send))
            HelpRow(HelpItem(L10n.text("h26n", language), L10n.text("h26d", language), Icons.Filled.History))
            HelpRow(HelpItem(L10n.text("h27n", language), L10n.text("h27d", language), symbol = "HEX"))
            HelpRow(HelpItem(L10n.text("h28n", language), L10n.text("h28d", language), Icons.Filled.Search))
            HelpRow(HelpItem(L10n.text("h29n", language), L10n.text("h29d", language), Icons.Filled.Save))
            HelpRow(HelpItem(L10n.text("h30n", language), L10n.text("h30d", language), Icons.Filled.ShowChart))
            HelpRow(HelpItem(L10n.text("h31n", language), L10n.text("h31d", language), Icons.Filled.AttachFile))
            HelpRow(HelpItem(L10n.text("h32n", language), L10n.text("h32d", language), symbol = "↻"))
            HelpRow(HelpItem(L10n.text("h33n", language), L10n.text("h33d", language), symbol = "≡"))
            HelpRow(HelpItem(L10n.text("h34n", language), L10n.text("h34d", language), symbol = "#"))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_remote", language)) {
            HelpRow(HelpItem(L10n.text("h35n", language), L10n.text("h35d", language), Icons.Filled.SportsEsports))
            HelpRow(HelpItem(L10n.text("h36n", language), L10n.text("h36d", language), Icons.Filled.Edit))
            HelpRow(HelpItem(L10n.text("h37n", language), L10n.text("h37d", language), Icons.Filled.Add))
            HelpRow(HelpItem(L10n.text("h38n", language), L10n.text("h38d", language), Icons.Filled.ArrowBack))
            HelpRow(HelpItem(L10n.text("h39n", language), L10n.text("h39d", language), Icons.Filled.FiberManualRecord))
            HelpRow(HelpItem(L10n.text("h40n", language), L10n.text("h40d", language), Icons.Filled.Menu))
            HelpRow(HelpItem(L10n.text("h41n", language), L10n.text("h41d", language), Icons.Filled.Delete))
            HelpRow(HelpItem(L10n.text("h42n", language), L10n.text("h42d", language), Icons.Filled.Share))
            HelpRow(HelpItem(L10n.text("h43n", language), L10n.text("h43d", language), Icons.Filled.ContentCopy))
            HelpRow(HelpItem(L10n.text("h44n", language), L10n.text("h44d", language), Icons.Filled.Delete))
            HelpRow(HelpItem(L10n.text("h45n", language), L10n.text("h45d", language), symbol = "✓"))
            HelpRow(HelpItem(L10n.text("h59n", language), L10n.text("h59d", language), Icons.Filled.SportsEsports))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_settings", language)) {
            HelpRow(HelpItem(L10n.text("h46n", language), L10n.text("h46d", language), Icons.Filled.Edit))
            HelpRow(HelpItem(L10n.text("h47n", language), L10n.text("h47d", language), Icons.Filled.Menu))
            HelpRow(HelpItem(L10n.text("h48n", language), L10n.text("h48d", language), Icons.Filled.Delete))
            HelpRow(HelpItem(L10n.text("h49n", language), L10n.text("h49d", language), symbol = "M"))
            HelpRow(HelpItem(L10n.text("h50n", language), L10n.text("h50d", language), symbol = "U"))
            HelpRow(HelpItem(L10n.text("h51n", language), L10n.text("h51d", language), symbol = if (language == "en") "A" else "文"))
            HelpRow(HelpItem(L10n.text("h52n", language), L10n.text("h52d", language), Icons.Filled.Settings))
        }
        Spacer(Modifier.height(10.dp))

        SectionCard(title = L10n.text("help_faq", language)) {
            HelpRow(HelpItem(L10n.text("h53n", language), L10n.text("h53d", language), symbol = "?"))
            HelpRow(HelpItem(L10n.text("h54n", language), L10n.text("h54d", language), symbol = "?"))
            HelpRow(HelpItem(L10n.text("h55n", language), L10n.text("h55d", language), symbol = "?"))
            HelpRow(HelpItem(L10n.text("h56n", language), L10n.text("h56d", language), symbol = "?"))
            HelpRow(HelpItem(L10n.text("h57n", language), L10n.text("h57d", language), symbol = "?"))
            HelpRow(HelpItem(L10n.text("h58n", language), L10n.text("h58d", language), symbol = "?"))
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
