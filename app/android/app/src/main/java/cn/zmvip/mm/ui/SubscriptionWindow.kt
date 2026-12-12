package cn.zmvip.mm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.SubscriptionAccount
import cn.zmvip.mm.data.SubscriptionModule
import coil.compose.AsyncImage
import com.google.gson.JsonElement

private data class LinkEntry(val title: String, val url: String, val desc: String)

private fun parseLinkEntries(element: JsonElement?): List<LinkEntry> {
    val array = element?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
    return array.mapNotNull { item ->
        val obj = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        val title = obj.get("title")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val url = obj.get("url")?.takeIf { !it.isJsonNull }?.asString
            ?: obj.get("link")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val desc = obj.get("desc")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (title.isBlank() && url.isBlank()) null else LinkEntry(title, url, desc)
    }
}

@Composable
fun SubscriptionModules(
    account: SubscriptionAccount?,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val modules = account?.modules.orEmpty().filter { it.enabled != 0 }
    if (modules.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        modules.forEach { module ->
            SubscriptionModuleCard(module, onOpenUrl)
        }
    }
}

@Composable
private fun SubscriptionModuleCard(module: SubscriptionModule, onOpenUrl: (String) -> Unit) {
    when (module.type) {
        "banner" -> BannerModule(module, onOpenUrl)
        "links" -> LinksModule(module, onOpenUrl)
        "button" -> ButtonModule(module, onOpenUrl)
        else -> TextModule(module, onOpenUrl)
    }
}

@Composable
private fun ModuleSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

@Composable
private fun BannerModule(module: SubscriptionModule, onOpenUrl: (String) -> Unit) {
    val image = ApiClient.absolute(module.image)
    ModuleSurface(onClick = module.link.takeIf { it.isNotBlank() }?.let { link -> { onOpenUrl(link) } }) {
        Column {
            if (!image.isNullOrBlank()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = image,
                        contentDescription = module.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f))
                                )
                            )
                    )
                }
            }
            Column(modifier = Modifier.padding(13.dp)) {
                if (module.title.isNotBlank()) {
                    Text(
                        module.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (module.content.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        module.content,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TextModule(module: SubscriptionModule, onOpenUrl: (String) -> Unit) {
    ModuleSurface(onClick = module.link.takeIf { it.isNotBlank() }?.let { link -> { onOpenUrl(link) } }) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (module.title.isNotBlank()) {
                Text(
                    module.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (module.content.isNotBlank()) {
                if (module.title.isNotBlank()) Spacer(Modifier.height(6.dp))
                Text(
                    module.content,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LinksModule(module: SubscriptionModule, onOpenUrl: (String) -> Unit) {
    val entries = parseLinkEntries(module.items)
    ModuleSurface {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            if (module.title.isNotBlank()) {
                Text(
                    module.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            if (entries.isEmpty()) {
                Text(
                    "暂无内容",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            entries.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = entry.url.isNotBlank()) { onOpenUrl(entry.url) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            entry.title.ifBlank { entry.url },
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.desc.isNotBlank()) {
                            Text(
                                entry.desc,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonModule(module: SubscriptionModule, onOpenUrl: (String) -> Unit) {
    ModuleSurface {
        Column(modifier = Modifier.padding(13.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = module.link.isNotBlank()) { onOpenUrl(module.link) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        module.title.ifBlank { "查看详情" },
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    if (module.link.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (module.content.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    module.content,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}
