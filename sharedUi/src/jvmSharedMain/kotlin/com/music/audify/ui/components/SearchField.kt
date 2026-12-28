package com.music.audify.ui.components

import com.music.audify.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.launch

/**
 * True where a search field sits on a surface its host draws — the top bar's
 * pill — so the field draws no fill of its own and takes that surface's height
 * rather than its own 48dp.
 */
val LocalSearchFieldOnSurface = staticCompositionLocalOf { false }

/**
 * The pill-shaped search field used at the top of the search page — a
 * magnifier that doubles as the submit button, a hint that gives way to typed
 * text, and a clear button once there is something to clear. Reused wherever
 * else the app needs the same "search this" affordance, such as filtering the
 * settings list.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester = remember { FocusRequester() },
    /** What the empty field says it is for — the one part that changes per screen. */
    placeholder: String = stringResource(Res.string.search_hint),
    modifier: Modifier = Modifier,
    /**
     * Replaces the field's own fill and height when set, for a host that dresses
     * it its own way (the glass pill on Settings). It must set its own height.
     */
    chrome: Modifier? = null,
    /** Reports whether the field has focus, for a host that shows something else while it has none. */
    onFocusChange: ((Boolean) -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hostedByTopBar = LocalSearchFieldOnSurface.current
    val submitRotation = remember { Animatable(0f) }
    val submitScope = rememberCoroutineScope()
    // The top bar's accessory is only 44dp tall. Keep its controls at the
    // compact 1.9.5 dimensions instead of letting 48dp standalone touch targets
    // overflow the accessory and distort its pill silhouette.
    val searchTargetSize = if (hostedByTopBar) 32.dp else AudifyDimensions.minimumTouchTarget
    val clearTargetSize = if (hostedByTopBar) 28.dp else AudifyDimensions.minimumTouchTarget
    // Teks yang diganti dari luar (panah saran, riwayat) membawa kursor ke akhir;
    // ketikan biasa tidak terpengaruh karena teksnya sudah sama dengan query.
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    LaunchedEffect(query) {
        if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    }
    // Both ways of saying "search this" do the same two things, so they're
    // written once here rather than twice.
    val submit = {
        if (query.isNotBlank()) {
            submitScope.launch {
                submitRotation.snapTo(0f)
                submitRotation.animateTo(360f, animationSpec = tween(durationMillis = 420))
                submitRotation.snapTo(0f)
            }
            onSubmit()
            focusManager.clearFocus()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hostedByTopBar) {
                    Modifier.fillMaxHeight()
                } else {
                    // Fixed height prevents the row from growing when text is entered
                    chrome ?: Modifier
                        .height(AudifyDimensions.standardControlHeight)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(AudifyCorners.control))
                },
            )
            .then(
                if (hostedByTopBar) Modifier.padding(start = 8.dp, end = 12.dp)
                else Modifier.padding(horizontal = 4.dp),
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The search button. It reads as one — a magnifier at the head of a
        // text field is the search affordance on every platform — and now that
        // pressing it is the only thing that runs a search, leaving it
        // decorative would mean the keyboard's own key was the single way in.
        Box(
            modifier = Modifier
                .size(searchTargetSize)
                .clip(CircleShape)
                .clickable(
                    enabled = query.isNotBlank(),
                    role = Role.Button,
                    onClick = submit,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = stringResource(Res.string.search),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(if (hostedByTopBar) 20.dp else 22.dp)
                    .graphicsLayer {
                        rotationZ = submitRotation.value
                        val pulse = 1f + (kotlin.math.sin(Math.toRadians(submitRotation.value.toDouble())) * 0.12f).toFloat()
                        scaleX = pulse
                        scaleY = pulse
                    },
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // A narrow field (the phone's, beside the account photo)
                    // must cut the hint short, not wrap it out of the pill.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    if (it.text != query) onQueryChange(it.text)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChange?.invoke(it.isFocused) },
            )
        }
        // Emptying the field is also how the recent searches are got back to,
        // so it needs to be one tap rather than a held backspace.
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(clearTargetSize)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        onQueryChange("")
                        // Clearing is an edit, not a dismissal: leave the user
                        // ready to immediately type their next search.
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.clear_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
