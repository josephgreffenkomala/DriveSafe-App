package com.example.drivesafe.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.drivesafe.resources.*
import org.jetbrains.compose.resources.*

private data class Asset(val resource: DrawableResource, val width: Float, val height: Float)

private val assets =
    mapOf(
        "f5_1066_container" to Asset(Res.drawable.f5_1066_container, 17f, 20f),
        "f5_1066_container1" to Asset(Res.drawable.f5_1066_container1, 13f, 20f),
        "f5_1066_container2" to Asset(Res.drawable.f5_1066_container2, 15f, 16f),
        "f5_1066_margin" to Asset(Res.drawable.f5_1066_margin, 24f, 18f),
        "f5_1066_container3" to Asset(Res.drawable.f5_1066_container3, 24f, 14f),
        "f5_1066_margin1" to Asset(Res.drawable.f5_1066_margin1, 24f, 23f),
        "f5_1066_margin2" to Asset(Res.drawable.f5_1066_margin2, 21.9f, 21.9f),
        "f5_1066_icon" to Asset(Res.drawable.f5_1066_icon, 20.0017f, 16f),
        "f5_1066_icon1" to Asset(Res.drawable.f5_1066_icon1, 33f, 41f),
        "f5_1066_container4" to Asset(Res.drawable.f5_1066_container4, 23.325f, 36f),
        "f5_1066_icon2" to Asset(Res.drawable.f5_1066_icon2, 20f, 24f),
        "f5_1066_container5" to Asset(Res.drawable.f5_1066_container5, 16f, 20f),
        "f5_1066_container6" to Asset(Res.drawable.f5_1066_container6, 18f, 18f),
        "f5_1066_container7" to Asset(Res.drawable.f5_1066_container7, 24f, 18f),
        "f5_1066_container8" to Asset(Res.drawable.f5_1066_container8, 22f, 22f),
        "f6_1336_container" to Asset(Res.drawable.f6_1336_container, 17f, 20f),
        "f6_1336_icon" to Asset(Res.drawable.f6_1336_icon, 20f, 24f),
        "f6_1336_container1" to Asset(Res.drawable.f6_1336_container1, 16f, 20f),
        "f6_1336_container2" to Asset(Res.drawable.f6_1336_container2, 18f, 18f),
        "f6_1336_container3" to Asset(Res.drawable.f6_1336_container3, 24f, 18f),
        "f6_1336_container4" to Asset(Res.drawable.f6_1336_container4, 22f, 22f),
        "f9_1827_container" to Asset(Res.drawable.f9_1827_container, 19.25f, 21f),
        "f9_1827_container1" to Asset(Res.drawable.f9_1827_container1, 18f, 18f),
        "f9_1827_margin" to Asset(Res.drawable.f9_1827_margin, 20f, 24f),
        "f9_1827_icon" to Asset(Res.drawable.f9_1827_icon, 20f, 24f),
        "f9_1827_container2" to Asset(Res.drawable.f9_1827_container2, 16f, 20f),
        "f9_1827_container3" to Asset(Res.drawable.f9_1827_container3, 18f, 18f),
        "f9_1827_container4" to Asset(Res.drawable.f9_1827_container4, 24f, 18f),
        "f9_1827_container5" to Asset(Res.drawable.f9_1827_container5, 22f, 22f),
        "f25_2103_container" to Asset(Res.drawable.f25_2103_container, 18f, 18f),
        "f25_2103_container1" to Asset(Res.drawable.f25_2103_container1, 19.25f, 21f),
        "f25_2103_container2" to Asset(Res.drawable.f25_2103_container2, 16f, 18f),
        "f25_2103_container3" to Asset(Res.drawable.f25_2103_container3, 22f, 16f),
        "f25_2103_icon" to Asset(Res.drawable.f25_2103_icon, 20f, 24f),
        "f25_2103_container4" to Asset(Res.drawable.f25_2103_container4, 16f, 20f),
        "f25_2103_container5" to Asset(Res.drawable.f25_2103_container5, 18f, 18f),
        "f25_2103_container6" to Asset(Res.drawable.f25_2103_container6, 24f, 18f),
        "f25_2103_container7" to Asset(Res.drawable.f25_2103_container7, 22f, 22f),
        "f6_1499_icon" to Asset(Res.drawable.f6_1499_icon, 20f, 24f),
        "f6_1499_container" to Asset(Res.drawable.f6_1499_container, 16f, 20f),
        "f6_1499_container1" to Asset(Res.drawable.f6_1499_container1, 44f, 44f),
        "f6_1499_container2" to Asset(Res.drawable.f6_1499_container2, 18f, 16f),
        "f6_1499_image" to Asset(Res.drawable.f6_1499_image, 24f, 24f),
        "f6_1499_container3" to Asset(Res.drawable.f6_1499_container3, 10f, 5f),
        "f6_1499_container4" to Asset(Res.drawable.f6_1499_container4, 18f, 18f),
        "f6_1499_container5" to Asset(Res.drawable.f6_1499_container5, 24f, 18f),
        "f6_1499_container6" to Asset(Res.drawable.f6_1499_container6, 22f, 22f),
        "f6_1688_icon" to Asset(Res.drawable.f6_1688_icon, 20f, 24f),
        "f6_1688_container" to Asset(Res.drawable.f6_1688_container, 16f, 20f),
        "f6_1688_container1" to Asset(Res.drawable.f6_1688_container1, 44f, 44f),
        "f6_1688_container2" to Asset(Res.drawable.f6_1688_container2, 18f, 16f),
        "f6_1688_image" to Asset(Res.drawable.f6_1688_image, 24f, 24f),
        "f6_1688_container3" to Asset(Res.drawable.f6_1688_container3, 10f, 5f),
        "f6_1688_container4" to Asset(Res.drawable.f6_1688_container4, 20f, 20f),
        "f6_1688_container5" to Asset(Res.drawable.f6_1688_container5, 18f, 18f),
        "f6_1688_container6" to Asset(Res.drawable.f6_1688_container6, 24f, 18f),
        "f6_1688_container7" to Asset(Res.drawable.f6_1688_container7, 22f, 22f),
        "f25_2305_current_location_map" to
            Asset(Res.drawable.f25_2305_current_location_map, 512f, 512f),
        "f25_2305_container" to Asset(Res.drawable.f25_2305_container, 16f, 20f),
        "f25_2305_background" to Asset(Res.drawable.f25_2305_background, 148f, 148f),
        "f25_2305_svg" to Asset(Res.drawable.f25_2305_svg, 190f, 190f),
        "f25_2305_container1" to Asset(Res.drawable.f25_2305_container1, 19f, 16f),
        "f25_2343_map" to Asset(Res.drawable.f25_2343_map, 188f, 188f),
        "f25_2343_container" to Asset(Res.drawable.f25_2343_container, 20f, 20f),
        "f25_2343_container1" to Asset(Res.drawable.f25_2343_container1, 16f, 20f),
        "f25_2343_container2" to Asset(Res.drawable.f25_2343_container2, 10.5f, 10.5f),
        "f25_2343_container3" to Asset(Res.drawable.f25_2343_container3, 11.6667f, 11.6667f),
        "f25_2343_container4" to Asset(Res.drawable.f25_2343_container4, 9.33333f, 9.33333f),
        "f25_2343_container5" to Asset(Res.drawable.f25_2343_container5, 20f, 20f),
        "f25_2474_group1" to Asset(Res.drawable.f25_2474_group1, 80f, 100f),
        "f25_2474_icon" to Asset(Res.drawable.f25_2474_icon, 80f, 100f),
        "f25_2474_icon1" to Asset(Res.drawable.f25_2474_icon1, 40.75f, 30.0625f),
        "f25_2474_background" to Asset(Res.drawable.f25_2474_background, 34f, 34f),
    )

@Composable
fun FigmaAsset(
    name: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    scale: ContentScale = ContentScale.Fit,
) {
    val asset = assets.getValue(name)
    Image(
        painterResource(asset.resource),
        description,
        modifier.then(Modifier.size(asset.width.dp, asset.height.dp)),
        contentScale = scale,
    )
}
