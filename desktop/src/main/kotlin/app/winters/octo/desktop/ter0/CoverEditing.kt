package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.MenuRow
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.system.DesktopServices
import app.winters.octo.desktop.system.FileRequest
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.onRightClick
import app.winters.octo.subsonic.PictureChange
import app.winters.octo.subsonic.SubsonicException
import app.winters.octo.subsonic.removePlaylistPicture
import app.winters.octo.subsonic.setPlaylistPicture
import app.winters.octo.subsonic.setArtistPicture
import app.winters.octo.subsonic.removeArtistPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// A picture: a frame with a hill and a sun (no camera), for choosing one.
val PictureIcon: ImageVector by lazy {
    ImageVector.Builder("Picture", 24.dp, 24.dp, 24f, 24f).apply {
        val line = SolidColor(Color.Black)
        path(stroke = line, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(5f, 4f); lineTo(19f, 4f); quadTo(21f, 4f, 21f, 6f); lineTo(21f, 18f); quadTo(21f, 20f, 19f, 20f)
            lineTo(5f, 20f); quadTo(3f, 20f, 3f, 18f); lineTo(3f, 6f); quadTo(3f, 4f, 5f, 4f); close()
        }
        path(stroke = line, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(3f, 16.5f); lineTo(8.5f, 11f); lineTo(14f, 16.5f); moveTo(12.5f, 15f); lineTo(15f, 12.5f); lineTo(21f, 18.5f)
        }
        path(stroke = line, strokeLineWidth = 1.8f) {
            moveTo(17.5f, 8.5f); arcTo(1.5f, 1.5f, 0f, true, true, 14.5f, 8.5f); arcTo(1.5f, 1.5f, 0f, true, true, 17.5f, 8.5f); close()
        }
    }.build()
}

private val PictureTypes = setOf("jpg", "jpeg", "png", "webp", "gif")

// A playlist's cover on its page, which its owner can change: under the
// pointer, a picture button (choose one) and, while it has one of its own,
// a bin (back to the made cover); a right click offers the same two.
@Composable
fun EditableCover(app: AppState, playlistId: String, editable: Boolean, modifier: Modifier, cover: @Composable (Modifier) -> Unit) {
    if (!editable || !Brand.OWN_PLAYLIST_COVERS) return cover(modifier)
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    val pointer = LocalPointer.current
    var busy by remember { mutableStateOf(false) }
    val own = OwnCovers.has(playlistId)
    val choose = { if (!busy) scope.changeCover(app, playlistId, { busy = it }, remove = false) }
    val clear = { if (!busy) scope.changeCover(app, playlistId, { busy = it }, remove = true) }
    Box(
        modifier
            .hoverable(hover)
            .onRightClick {
                app.popups.showAt(pointer.point) { close ->
                    MenuRow("Choose a picture…", { close(); choose() }, PictureIcon)
                    MenuRow("Use the made cover", { close(); clear() }, OctoIcons.Delete, enabled = own)
                }
            },
    ) {
        cover(Modifier.matchParentSize())
        if (hovered || busy) {
            Row(Modifier.align(Alignment.BottomEnd).padding(Space.S), horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                CoverButton(PictureIcon, "Choose a picture", choose)
                if (own) CoverButton(OctoIcons.Delete, "Use the made cover", clear)
            }
        }
    }
}

@Composable
internal fun EditableArtistPicture(
    app: AppState,
    artistId: String,
    modifier: Modifier,
    onPictureChanged: suspend () -> Unit,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
    picture: @Composable (Modifier) -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    val pointer = LocalPointer.current
    var busy by remember(artistId) { mutableStateOf(false) }
    fun change(remove: Boolean) {
        if (busy) return
        val connection = app.connection ?: return
        busy = true
        scope.launch {
            try {
                val outcome = if (remove) connection.client.removeArtistPicture(artistId) else {
                    val file = DesktopServices.files.choose(FileRequest("Choose the artist’s picture", extensions = PictureTypes))
                        ?: return@launch
                    val maxSize = 10 * 1024 * 1024
                    if (file.extension.lowercase() !in PictureTypes || file.length() !in 1L..maxSize.toLong()) {
                        app.notice = "Choose a JPEG, PNG, WebP or GIF up to 10 MB."
                        return@launch
                    }
                    val bytes = withContext(Dispatchers.IO) { file.inputStream().use { it.readNBytes(maxSize + 1) } }
                    if (bytes.isEmpty() || bytes.size > maxSize) {
                        app.notice = "Choose a picture up to 10 MB."
                        return@launch
                    }
                    connection.client.setArtistPicture(artistId, bytes, file.name)
                }
                if (app.connection !== connection) return@launch
                when (outcome) {
                    PictureChange.Done -> onPictureChanged()
                    PictureChange.Refused -> app.notice = "Navidrome denied the change. Check artwork upload permissions."
                    PictureChange.Failed -> app.notice = "Couldn’t change the artist picture on Navidrome."
                }
            } catch (_: SubsonicException) {
                app.notice = "Picture updated. Reopen the artist page to refresh it."
            } catch (_: IOException) {
                app.notice = "Couldn’t read the picture or refresh it from Navidrome."
            } finally {
                busy = false
            }
        }
    }
    Box(modifier.hoverable(hover).onRightClick {
        app.popups.showAt(pointer.point) { close ->
            MenuRow("Choose a picture…", { close(); change(false) }, PictureIcon, enabled = !busy)
            MenuRow("Use default picture", { close(); change(true) }, OctoIcons.Delete, enabled = !busy)
            menu(close)
        }
    }) {
        picture(Modifier.matchParentSize())
        if (hovered && !busy) {
            Box(Modifier.align(Alignment.BottomEnd).padding(Space.S)) {
                CoverButton(PictureIcon, "Choose the artist’s picture") { change(false) }
            }
        }
    }
}

@Composable
private fun CoverButton(icon: ImageVector, name: String, onClick: () -> Unit) {
    Box(Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape)) {
        IconAction(icon, name, onClick, size = ControlHeight.M, iconSize = IconSize.Toolbar, tint = Color.White)
    }
}

private fun CoroutineScope.changeCover(app: AppState, id: String, busy: (Boolean) -> Unit, remove: Boolean) {
    val client = app.connection?.client ?: return
    launch {
        val outcome = if (remove) {
            busy(true)
            client.removePlaylistPicture(id)
        } else {
            val file = DesktopServices.files.choose(FileRequest("Choose the playlist's picture", extensions = PictureTypes)) ?: return@launch
            if (file.extension.lowercase() !in PictureTypes) {
                app.notice = "That isn't a picture Navidrome takes (JPEG, PNG, WebP or GIF)."
                return@launch
            }
            busy(true)
            client.setPlaylistPicture(id, file.readBytes(), file.name)
        }
        busy(false)
        when (outcome) {
            PictureChange.Done -> {
                OwnCovers.readAgain()
                app.refreshPlaylists()
            }
            PictureChange.Refused -> app.notice = "Navidrome didn't allow it: pictures need an admin account, or EnableArtworkUpload."
            PictureChange.Failed -> app.notice = "The picture couldn't be changed. Is Navidrome 0.61 or later?"
        }
    }
}
