package com.example.drivesafe.ui.emergency

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drivesafe.model.*
import com.example.drivesafe.ui.components.*
import com.example.drivesafe.ui.home.profileLabel
import com.example.drivesafe.ui.theme.*
import com.example.drivesafe.viewmodel.CountdownUi

@Composable
fun EmergencyScreen(
    countdown: CountdownUi?,
    event: AccidentEvent?,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    cancelling: Boolean,
    online: Boolean,
    config: DeviceConfig,
) {
    val uri = LocalUriHandler.current
    if (countdown != null) {
        Box(Modifier.fillMaxSize().background(Color(0xFFE53935))) {
            FigmaAsset(
                "f25_2305_current_location_map",
                Modifier.fillMaxSize().alpha(.2f),
                scale = ContentScale.Crop,
            )
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 40.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Surface(color = Color.White.copy(alpha = .2f), shape = CircleShape) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FigmaAsset("f25_2305_container")
                        Text(
                            "DriveSafe",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                // The exported alert illustration includes its original shadow bounds.
                Box(Modifier.height(72.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    FigmaAsset(
                        "f25_2305_background",
                        Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true)
                            .offset(y = (-13).dp)
                            .requiredSize(148.dp),
                    )
                }
                Text(
                    "KECELAKAAN\nTERDETEKSI!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (online) "Sinyal darurat akan dikirim ke kontak\ndarurat Anda dalam…"
                    else
                        "Koneksi alat terputus. Gunakan tombol fisik\npada alat untuk membatalkan alarm.",
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Box(Modifier.size(192.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.requiredSize(300.dp)
                            .background(Color.White.copy(alpha = .3f), CircleShape)
                    )
                    FigmaAsset("f25_2305_svg")
                    Text(
                        if (online) countdown.secondsLeft.toString() else "—",
                        fontSize = 48.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
                Button(
                    onClick = onCancel,
                    enabled = countdown.canCancel && online && !cancelling,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFFE53935),
                            disabledContainerColor = Color.White.copy(alpha = .6f),
                            disabledContentColor = Color(0xFF93000D),
                        ),
                ) {
                    Text(
                        if (cancelling) "MENUNGGU KONFIRMASI…"
                        else if (!countdown.canCancel) "TUNGGU SEBENTAR…" else "SAYA BAIK-BAIK SAJA"
                    )
                }
                Text(
                    "Pembatalan juga tersedia lewat tombol fisik alat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().background(PageBackground).verticalScroll(rememberScrollState())
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFB72F2A), Color(0xFF93000D)))
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("⚠", color = Color.White, fontSize = 56.sp)
                Text(
                    "KECELAKAAN\nTERDETEKSI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Segera berikan pertolongan!",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedCard(
                    colors = CardDefaults.outlinedCardColors(containerColor = PageBackground),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFE53935)),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(
                                Modifier.size(48.dp).background(Color(0xFFFFDAD6), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                FigmaAsset("f25_2343_container")
                            }
                            Column {
                                Text(
                                    "Kecelakaan\nterdeteksi!",
                                    color = Color(0xFFB72F2A),
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Text(
                                    if (event?.timestampEpoch != null && event.timestampEpoch > 0)
                                        kotlinx.datetime.Instant.fromEpochSeconds(
                                                event.timestampEpoch
                                            )
                                            .toString()
                                    else "Waktu GPS belum tersedia",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                        }
                        HorizontalDivider(color = Outline)
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "KENDARAAN",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                                Text(
                                    profileLabel(config.profile),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "G-FORCE",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                                Text(
                                    event?.let { "${kotlin.math.round(it.gForce*100)/100}g" }
                                        ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                        Text(
                            "TIPE BENTURAN",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                        Text(
                            event?.typeName?.ifBlank { "Tidak diketahui" } ?: "Menunggu data alat",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                if (event != null) {
                    val locationAvailable =
                        event.latitude in -90.0..90.0 &&
                            event.longitude in -180.0..180.0 &&
                            (event.latitude != 0.0 || event.longitude != 0.0)
                    Surface(color = SurfaceSoft, shape = RoundedCornerShape(12.dp)) {
                        Row(
                            Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(
                                Modifier.size(40.dp).background(Color(0xFFD8E2FF), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                FigmaAsset("f25_2343_container1")
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Lokasi Kejadian", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (locationAvailable) "${event.latitude}, ${event.longitude}"
                                    else "GPS belum tersedia",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Muted,
                                )
                                if (locationAvailable)
                                    TextButton(
                                        onClick = {
                                            runCatching {
                                                uri.openUri(
                                                    "https://www.google.com/maps?q=${event.latitude},${event.longitude}"
                                                )
                                            }
                                        }
                                    ) {
                                        Text("Buka di Google Maps")
                                        Spacer(Modifier.width(6.dp))
                                        FigmaAsset("f25_2343_container2")
                                    }
                            }
                            if (locationAvailable)
                                FigmaAsset(
                                    "f25_2343_map",
                                    Modifier.size(94.dp),
                                    description = "Illustrasi peta",
                                    scale = ContentScale.Crop,
                                )
                        }
                    }
                    Text("Status dari alat", style = MaterialTheme.typography.titleSmall)
                    Text(
                        when (event.phase) {
                            EventPhase.SENDING -> "Alat sedang mengirim pesan darurat…"
                            EventPhase.SENT ->
                                "Alat telah menyelesaikan proses pengiriman. Penerimaan SMS oleh tiap kontak belum dapat diverifikasi."
                            else -> "Status pengiriman belum diketahui."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    config.contacts
                        .sortedBy { it.priority }
                        .forEach { c ->
                            OutlinedCard(
                                colors =
                                    CardDefaults.outlinedCardColors(containerColor = Color.White)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        Modifier.size(40.dp)
                                            .background(Color(0xFFE1E3E4), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            c.name.take(2).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name)
                                        Text(
                                            c.phone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Muted,
                                        )
                                    }
                                    Text(
                                        "Prioritas ${c.priority}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Muted,
                                    )
                                }
                            }
                        }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Tutup rincian")
                    }
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Menunggu rincian kejadian dari alat…")
                }
            }
        }
    }
}

@Composable
fun CancelledScreen(onHome: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(PageBackground).verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Safe, Color(0xFF16A34A))))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FigmaAsset("f25_2474_group1")
            Text(
                "FALSE ALARM\nDIBATALKAN",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFFE8F5E9), PageBackground)))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier.size(248.dp).background(Color(0xFF2E7D32).copy(alpha = .1f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(152.dp, 172.dp).background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    FigmaAsset("f25_2474_icon")
                    FigmaAsset("f25_2474_icon1")
                }
            }
            Text("Aman!", color = Color(0xFF2E7D32))
            Text(
                "Alat mengonfirmasi pembatalan alarm.\nPengiriman darurat dibatalkan.",
                textAlign = TextAlign.Center,
                color = Muted,
            )
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    FigmaAsset("f25_2474_background")
                    Column {
                        Text(
                            "STATUS PEMBATALAN",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                        Text("Dikonfirmasi oleh alat", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Button(
                onClick = onHome,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandDeep),
            ) {
                Text("Kembali ke Home")
            }
        }
    }
}
