package net.minittu.dllocalsound.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.minittu.dllocalsound.api

@Composable
fun SettingsScreen(modifier: Modifier, onLogout: () -> Unit) {
    Column(modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 16.dp)) {
        Text("設定", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("サーバー", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(api.server, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("コンテンツ", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
        SwitchRow("ボイス・ASMRのみ表示", "作品タイプがボイス・ASMR以外の作品を一覧から除外します", api.voiceOnly) { api.changeVoiceOnly(it) }
        Text("非表示にする作品", fontSize = 16.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        listOf("非表示にしない", "R-18のみ", "R-18とR-15").forEachIndexed { level, label ->
            RadioRow(label, api.hideLevel == level) { api.changeHideLevel(level) }
        }
        Text(
            "ライブラリ、ホーム、お気に入り、プレイリスト、サークル・声優・ジャンルの一覧から除外します。",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("再生", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
        SwitchRow("続きから再生", "オフにすると、作品もトラックも常に最初から再生します", api.resumePlayback) { api.changeResumePlayback(it) }
        SwitchRow("スピーカーでは再生しない", "実際の出力先が本体スピーカーのときは再生を止めます", api.muteSpeaker) { api.changeMuteSpeaker(it) }
        SwitchRow("ロック画面のカバーをダミーにする", "ロック画面と通知に出るカバー画像を無地の画像に置き換えます", api.dummyArt) { api.changeDummyArt(it) }
        HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            "ログアウト", fontSize = 16.sp, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onLogout).padding(horizontal = 20.dp, vertical = 18.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick)
        Text(label, fontSize = 15.sp)
    }
}

@Composable
private fun SwitchRow(label: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, fontSize = 16.sp)
            Text(note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(checked, onChange)
    }
}
