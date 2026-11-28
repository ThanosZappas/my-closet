package com.mycloset.ui.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mycloset.R
import com.mycloset.container
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.ui.common.formatStars
import com.mycloset.ui.common.icon
import com.mycloset.ui.common.label
import com.mycloset.ui.components.ClosetChip
import com.mycloset.ui.components.ClosetSnackbar
import com.mycloset.ui.components.FieldLabel
import com.mycloset.ui.components.GlassIconButton
import com.mycloset.ui.components.OutfitPhoto
import com.mycloset.ui.components.PrimaryButton
import com.mycloset.ui.components.SelectTile
import com.mycloset.ui.components.SoftIconButton
import com.mycloset.ui.components.StarRating
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.components.softShadow
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import com.mycloset.ui.theme.Serif
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(onClose: () -> Unit, onSaved: (id: Long, isNew: Boolean) -> Unit) {
    val vm = closetViewModel { c, h -> EditorViewModel(h, c.outfits, c.photos, c.settings, c.scope) }
    val state by vm.state.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    val context = LocalContext.current
    val d = state.draft
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var newTag by rememberSaveable { mutableStateOf(false) }
    var pendingCamera by rememberSaveable { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        vm.errorEvents.collect { snackbar.showSnackbar(context.getString(it)) }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        vm.importPhotos(uris)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCamera
        pendingCamera = null
        if (ok && uri != null) vm.importPhotos(listOf(uri), cropAfter = true)
    }
    fun openCamera() {
        val uri = context.container.photos.newCameraUri()
        pendingCamera = uri
        runCatching { camera.launch(uri) }.onFailure {
            pendingCamera = null
            scope.launch { snackbar.showSnackbar(context.getString(R.string.editor_camera_unavailable)) }
        }
    }
    fun openGallery() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun close() = if (vm.isDirty) confirmDiscard = true else onClose()

    BackHandler(enabled = state.cropping == null) { close() }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SoftIconButton(Icons.Rounded.Close, stringResource(R.string.action_close), ::close)
                Text(
                    stringResource(if (state.isNew) R.string.editor_new else R.string.editor_edit),
                    style = ClosetType.headline.copy(fontSize = ClosetType.section.fontSize),
                    color = c.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.action_save),
                    style = ClosetType.bodyStrong,
                    color = c.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .pressable { vm.save(onSaved) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }

            PhotoStrip(
                photos = d.photos,
                importing = state.importing,
                onCamera = ::openCamera,
                onGallery = ::openGallery,
                onCrop = { vm.openCrop(it) },
                onCover = vm::makeCover,
                onRemove = vm::removePhoto,
            )

            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(22.dp))
                FieldLabel(stringResource(R.string.editor_name), hint = stringResource(R.string.editor_optional))
                InputBox(
                    value = d.name,
                    onChange = vm::setName,
                    placeholder = stringResource(R.string.editor_name_hint),
                    singleLine = true,
                )

                Spacer(Modifier.height(22.dp))
                FieldLabel(stringResource(R.string.editor_temperature), hint = stringResource(R.string.editor_pick_any))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemperatureBand.entries.forEach { b ->
                        SelectTile(b.label(vm.unit), b.icon, b in d.temperatures, { vm.toggle(b) }, Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(22.dp))
                FieldLabel(stringResource(R.string.editor_season))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Season.entries.forEach { s -> ClosetChip(s.label(), s in d.seasons, { vm.toggle(s) }, showCheck = true) }
                }

                Spacer(Modifier.height(22.dp))
                FieldLabel(stringResource(R.string.editor_occasion))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Occasion.entries.forEach { o -> ClosetChip(o.label(), o in d.occasions, { vm.toggle(o) }, showCheck = true) }
                    tags.forEach { t -> ClosetChip(t.name, t.id in d.tagIds, { vm.toggleTag(t.id) }, showCheck = true, icon = Icons.Rounded.Sell.takeIf { t.id !in d.tagIds }) }
                    ClosetChip(stringResource(R.string.editor_new_tag), false, { newTag = true }, icon = Icons.Rounded.Add, dashed = true)
                }

                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel(
                            stringResource(R.string.editor_rating),
                            hint = if (d.rating > 0) formatStars(d.rating) else null,
                            modifier = Modifier.padding(end = 18.dp),
                        )
                        StarRating(d.rating, size = 30.dp, spacing = 3.dp, onChange = vm::setRating)
                    }
                    Box(Modifier.width(1.dp).height(56.dp).background(c.line))
                    Spacer(Modifier.width(18.dp))
                    Column {
                        FieldLabel(stringResource(R.string.editor_layers))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LayersGlyph(d.layers)
                            Spacer(Modifier.width(10.dp))
                            Stepper(d.layers, vm::setLayers)
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                FieldLabel(stringResource(R.string.editor_notes), hint = stringResource(R.string.editor_optional))
                InputBox(
                    value = d.notes,
                    onChange = vm::setNotes,
                    placeholder = stringResource(R.string.editor_notes_hint),
                    singleLine = false,
                    minHeight = 104,
                )
                Spacer(Modifier.navigationBarsPadding().height(130.dp))
            }
        }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.background, c.background), startY = 0f))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 14.dp),
        ) {
            AnimatedContent(state.saving, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "save") { saving ->
                if (saving) {
                    Box(
                        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(c.primary),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = c.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) }
                } else {
                    PrimaryButton(stringResource(R.string.editor_save), { vm.save(onSaved) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
                }
            }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp),
        ) { ClosetSnackbar(it) }

        AnimatedVisibility(
            visible = state.cropping != null,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f),
        ) {
            val file = state.cropping
            if (file != null) {
                CropOverlay(
                    file = file,
                    onCancel = { vm.openCrop(null) },
                    onDone = { turns, rect -> vm.applyCrop(file, turns, rect) },
                )
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.editor_discard_title), style = ClosetType.headline, color = c.text) },
            text = { Text(stringResource(R.string.editor_discard_body), style = ClosetType.body, color = c.text2) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) {
                    Text(stringResource(R.string.editor_discard), style = ClosetType.bodyStrong, color = c.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.editor_keep), style = ClosetType.bodyStrong, color = c.text2)
                }
            },
        )
    }
    if (newTag) {
        TagNameDialog(
            title = stringResource(R.string.tag_dialog_title),
            initial = "",
            onConfirm = { vm.addTag(it); newTag = false },
            onDismiss = { newTag = false },
        )
    }
}

@Composable
private fun PhotoStrip(
    photos: List<String>,
    importing: Int,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onCrop: (String) -> Unit,
    onCover: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val c = ClosetTheme.colors
    if (photos.isEmpty() && importing == 0) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp).height(176.dp).dashedBox(c.line, 24f),
        ) {
            BigPick(Icons.Rounded.CameraAlt, stringResource(R.string.editor_camera), onCamera, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 26.dp).background(c.line))
            BigPick(Icons.Rounded.PhotoLibrary, stringResource(R.string.editor_gallery), onGallery, Modifier.weight(1f))
        }
        Text(
            stringResource(R.string.editor_photos_hint),
            style = ClosetType.caption,
            color = c.text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "add") {
            Column(Modifier.size(width = 104.dp, height = 140.dp).dashedBox(c.line, 18f)) {
                SmallPick(Icons.Rounded.CameraAlt, stringResource(R.string.editor_camera), onCamera, Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 14.dp).background(c.line))
                SmallPick(Icons.Rounded.PhotoLibrary, stringResource(R.string.editor_gallery), onGallery, Modifier.weight(1f))
            }
        }
        itemsIndexed(photos, key = { _, f -> f }) { index, file ->
            PhotoTile(file, index == 0, onCrop, onCover, onRemove, Modifier.animateItem())
        }
        items(importing, key = { "loading-$it" }) {
            Box(
                Modifier.size(width = 104.dp, height = 140.dp).clip(RoundedCornerShape(18.dp)).background(c.soft),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun PhotoTile(
    file: String,
    isCover: Boolean,
    onCrop: (String) -> Unit,
    onCover: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = ClosetTheme.colors
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Box(modifier) {
        Box(
            Modifier
                .size(width = 104.dp, height = 140.dp)
                .softShadow(shape, 8.dp)
                .clip(shape)
                .pressable { menu = true },
        ) {
            OutfitPhoto(file, Modifier.fillMaxSize(), thumbnail = true)
            GlassIconButton(
                Icons.Rounded.Crop, stringResource(R.string.editor_crop), { onCrop(file) },
                size = 30.dp, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
            )
            AnimatedVisibility(
                isCover,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                Text(
                    stringResource(R.string.editor_cover),
                    style = ClosetType.eyebrow.copy(fontSize = ClosetType.navLabel.fontSize),
                    color = Color(0xFF151515),
                    modifier = Modifier
                        .padding(7.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.White.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
        DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = c.surfaceHigh,
            border = BorderStroke(1.dp, c.line),
        ) {
            if (!isCover) MenuRow(Icons.Rounded.Star, stringResource(R.string.editor_make_cover)) { menu = false; onCover(file) }
            MenuRow(Icons.Rounded.Crop, stringResource(R.string.editor_crop)) { menu = false; onCrop(file) }
            MenuRow(Icons.Rounded.DeleteOutline, stringResource(R.string.editor_remove_photo), c.danger) { menu = false; onRemove(file) }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, tint: Color = ClosetTheme.colors.text, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = ClosetType.bodyStrong, color = tint) },
        leadingIcon = { Icon(icon, null, tint = tint.copy(alpha = 0.8f)) },
        onClick = onClick,
    )
}

@Composable
private fun BigPick(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val c = ClosetTheme.colors
    Column(
        modifier.fillMaxHeight().pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = c.accent, modifier = Modifier.size(26.dp)) }
        Spacer(Modifier.height(10.dp))
        Text(label, style = ClosetType.bodyStrong, color = c.text)
    }
}

@Composable
private fun SmallPick(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val c = ClosetTheme.colors
    Column(
        modifier.fillMaxWidth().pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = ClosetType.caption, color = c.text2)
    }
}

private fun Modifier.dashedBox(color: Color, radiusDp: Float) = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
        cornerRadius = CornerRadius(radiusDp.dp.toPx()),
    )
}

@Composable
private fun LayersGlyph(layers: Int) {
    val c = ClosetTheme.colors
    Column(Modifier.width(30.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until 5) {
            val on = i >= 5 - layers
            Box(
                Modifier
                    .fillMaxWidth(if (on) 1f - (4 - i) * 0.08f else 0.5f)
                    .align(Alignment.CenterHorizontally)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (on) c.bar else c.track),
            )
        }
    }
}

@Composable
private fun Stepper(value: Int, onChange: (Int) -> Unit) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier.clip(shape).background(c.field).border(1.dp, c.line, shape).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SoftIconButton(Icons.Rounded.Remove, null, { onChange(value - 1) }, size = 36.dp, shape = RoundedCornerShape(11.dp))
        AnimatedContent(value, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "layers") {
            Text(
                "$it",
                style = TextStyle(fontFamily = Serif, fontSize = ClosetType.section.fontSize),
                color = c.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(30.dp),
            )
        }
        SoftIconButton(Icons.Rounded.Add, null, { onChange(value + 1) }, size = 36.dp, shape = RoundedCornerShape(11.dp))
    }
}

@Composable
fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
    minHeight: Int = 50,
    focusRequester: FocusRequester? = null,
    onDone: (() -> Unit)? = null,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight.dp)
            .clip(shape)
            .background(c.field)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 15.dp, vertical = 14.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) Text(placeholder, style = ClosetType.body, color = c.text3)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            textStyle = ClosetType.body.copy(color = c.text),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        )
    }
}

@Composable
fun TagNameDialog(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String = stringResource(R.string.tag_dialog_hint),
) {
    val c = ClosetTheme.colors
    var name by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(26.dp),
        title = { Text(title, style = ClosetType.headline, color = c.text) },
        text = {
            InputBox(
                value = name,
                onChange = { name = it.take(30) },
                placeholder = placeholder,
                singleLine = true,
                focusRequester = focus,
                onDone = { if (name.isNotBlank()) onConfirm(name.trim()) },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim()) }) {
                Text(stringResource(R.string.action_save), style = ClosetType.bodyStrong, color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = ClosetType.bodyStrong, color = c.text2)
            }
        },
    )
}
