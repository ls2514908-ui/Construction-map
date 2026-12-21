package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FeedPost
import com.example.data.ImageUtils
import com.example.data.Job
import com.example.data.ObraTrades
import com.example.data.PublicProfile
import com.example.data.formatMoney
import com.example.ui.components.AccountBlockedBanner
import com.example.ui.components.Base64OrFallbackImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PendingClosureBanner
import com.example.ui.components.RatingSummaryChip
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberInk
import com.example.ui.theme.AmberObra
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldSoft
import com.example.viewmodel.ObraLinkViewModel
import com.example.viewmodel.hasPendingClosureFor
import com.example.viewmodel.isAccountBlocked
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: ObraLinkViewModel,
    myProfile: PublicProfile?,
    publicProfiles: List<PublicProfile>,
    posts: List<FeedPost>,
    favoriteIds: Set<String>,
    myJobs: List<Job>,
    isBusy: Boolean,
    onOpenJob: (String) -> Unit,
    onOpenClosure: (String) -> Unit,
    onOpenAppeal: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTrade by remember { mutableStateOf("Todos") }
    var onlySaved by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var requestTargetPost by remember { mutableStateOf<FeedPost?>(null) }

    val pendingClosureJob = remember(myJobs, viewModel.currentUserId) {
        hasPendingClosureFor(viewModel.currentUserId, myJobs)
    }
    val blocked = isAccountBlocked(myProfile)

    val filteredPosts = remember(posts, selectedTrade, onlySaved, favoriteIds) {
        posts.filter { post ->
            val tradeMatch = selectedTrade == "Todos" || post.trade == selectedTrade
            val savedMatch = !onlySaved || post.id in favoriteIds
            tradeMatch && savedMatch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ConstruRed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Proyectos terminados y paquetes cotizables cerca de ti",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (blocked && myProfile != null) {
                item {
                    AccountBlockedBanner(
                        accountStatusRaw = myProfile.accountStatus,
                        ratingAvg = myProfile.ratingAvg,
                        onAppealClick = onOpenAppeal,
                    )
                }
            } else if (pendingClosureJob != null) {
                item {
                    PendingClosureBanner(
                        jobTitle = pendingClosureJob.title,
                        onResolveClick = { onOpenClosure(pendingClosureJob.id) },
                    )
                }
            }

            // Filter row
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = onlySaved,
                            onClick = { onlySaved = !onlySaved },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (onlySaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Guardados") },
                            modifier = Modifier.testTag("filter_saved_chip"),
                        )
                    }
                    items(listOf("Todos") + ObraTrades.ALL) { trade ->
                        FilterChip(
                            selected = selectedTrade == trade,
                            onClick = { selectedTrade = trade },
                            label = { Text(trade) },
                            modifier = Modifier.testTag("feed_trade_${trade.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredPosts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Storefront,
                        title = if (onlySaved) "Aún no guardas publicaciones" else "Sin publicaciones en este rubro",
                        subtitle = if (onlySaved) {
                            "Toca el ícono de marcador en cualquier proyecto o paquete para consultarlo después."
                        } else {
                            "Comparte tu primer trabajo terminado o paquete de servicio para recibir solicitudes de cotización."
                        },
                        actionLabel = if (!blocked && pendingClosureJob == null && myProfile != null) "Publicar ahora" else null,
                        onAction = { showCreateSheet = true },
                    )
                }
            } else {
                items(filteredPosts, key = { it.id }) { post ->
                    val isSaved = post.id in favoriteIds
                    val isMine = post.authorId == viewModel.currentUserId
                    FeedPostCard(
                        post = post,
                        isSaved = isSaved,
                        isMine = isMine,
                        canRequest = !blocked && pendingClosureJob == null && !isMine,
                        onToggleSave = { viewModel.toggleFavorite(post.id, isSaved) },
                        onShare = {
                            val shareText = buildString {
                                append("${post.title} — ${post.trade}\n")
                                append("Por: ${post.authorName}")
                                post.referencePrice?.let { append("\nPrecio ref.: ${formatMoney(it, post.currency)}") }
                                append("\nEncuentra este servicio en ConstruRed.")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Compartir publicación"))
                        },
                        onRequestQuote = { requestTargetPost = post },
                    )
                }
            }
        }

        if (myProfile != null && !blocked && pendingClosureJob == null) {
            ExtendedFloatingActionButton(
                onClick = { showCreateSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("publish_post_fab"),
                containerColor = AmberObra,
                contentColor = Color.White,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Publicar") },
            )
        }
    }

    if (showCreateSheet && myProfile != null) {
        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }) {
            CreatePostSheetContent(
                myProfile = myProfile,
                isBusy = isBusy,
                onPublish = { type, title, desc, trade, price, showcaseKey, imageBase64 ->
                    viewModel.publishPost(
                        author = myProfile,
                        postType = type,
                        title = title,
                        description = desc,
                        trade = trade,
                        referencePrice = price,
                        showcaseKey = showcaseKey,
                        imageBase64 = imageBase64,
                        onSuccess = { showCreateSheet = false },
                    )
                },
            )
        }
    }

    requestTargetPost?.let { targetPost ->
        if (myProfile != null) {
            val providerProfile = publicProfiles.firstOrNull { it.userId == targetPost.authorId }
                ?: PublicProfile(
                    userId = targetPost.authorId,
                    displayName = targetPost.authorName,
                    zoneLabel = targetPost.authorZone,
                    trades = listOf(targetPost.trade),
                )
            QuickQuoteRequestDialog(
                targetName = targetPost.authorName,
                defaultTrade = targetPost.trade,
                defaultTitle = "Cotización: ${targetPost.title.take(40)}",
                isBusy = isBusy,
                onDismiss = { requestTargetPost = null },
                onSubmit = { title, desc, photoBase64 ->
                    viewModel.createJobRequest(
                        clientProfile = myProfile,
                        providerProfile = providerProfile,
                        trade = targetPost.trade,
                        title = title,
                        description = desc,
                        photoBase64 = photoBase64,
                        existingJobs = myJobs,
                        onCreated = { jobId ->
                            requestTargetPost = null
                            onOpenJob(jobId)
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun FeedPostCard(
    post: FeedPost,
    isSaved: Boolean,
    isMine: Boolean,
    canRequest: Boolean,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onRequestQuote: () -> Unit,
) {
    val isPackage = post.postType == "SERVICE_PACKAGE"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_post_card_${post.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Author Header (Instagram style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UserAvatar(name = post.authorName, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = post.authorZone?.takeIf { it.isNotBlank() } ?: "Zona aproximada",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                RatingSummaryChip(post.authorRating, post.authorReviewsCount)
            }

            // Visual media
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
            ) {
                Base64OrFallbackImage(
                    base64 = post.imageBase64,
                    showcaseKey = post.showcaseKey,
                    contentDescription = post.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = post.trade,
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    StatusPill(
                        text = if (isPackage) "Paquete" else "Portafolio",
                        containerColor = if (isPackage) AmberSoft else EmeraldSoft,
                        contentColor = if (isPackage) AmberInk else EmeraldInk,
                    )
                }
            }

            // eBay-style price + actions + copy
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (post.referencePrice != null && post.referencePrice > 0) {
                            Text(
                                text = "Ref. ${formatMoney(post.referencePrice, post.currency)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberObra,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleSave,
                            modifier = Modifier.testTag("save_post_${post.id}"),
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isSaved) "Quitar de favoritos" else "Guardar favorito",
                                tint = if (isSaved) AmberObra else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("share_post_${post.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (!post.description.isNullOrBlank()) {
                    Text(
                        text = post.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (canRequest) {
                    Button(
                        onClick = onRequestQuote,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_quote_${post.id}"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.RequestQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Solicitar cotización")
                    }
                } else if (isMine) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Tu publicación · ${post.savesCount} guardado(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreatePostSheetContent(
    myProfile: PublicProfile,
    isBusy: Boolean,
    onPublish: (type: String, title: String, desc: String, trade: String, price: Double?, showcaseKey: String, imageBase64: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var postType by remember { mutableStateOf("SERVICE_PACKAGE") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var trade by remember { mutableStateOf(myProfile.trades.firstOrNull() ?: ObraTrades.ALL.first()) }
    var priceText by remember { mutableStateOf("") }
    var showcaseKey by remember { mutableStateOf("tile") }
    var imageBase64 by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToBase64(context, uri)?.let { imageBase64 = it }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Nueva publicación", style = MaterialTheme.typography.titleLarge)

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val opts = listOf("SERVICE_PACKAGE" to "Paquete con precio", "PORTFOLIO" to "Portafolio")
            opts.forEachIndexed { idx, (code, label) ->
                SegmentedButton(
                    selected = postType == code,
                    onClick = { postType = code },
                    shape = SegmentedButtonDefaults.itemShape(idx, opts.size),
                ) { Text(label, maxLines = 1) }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Título del proyecto o paquete") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("post_title_input"),
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Descripción, alcance o materiales incluidos") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("post_desc_input"),
        )

        if (postType == "SERVICE_PACKAGE") {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Precio de referencia (MXN)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Text("Oficio", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObraTrades.ALL.forEach { t ->
                FilterChip(
                    selected = trade == t,
                    onClick = { trade = t },
                    label = { Text(t) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (imageBase64 != null) "Foto lista" else "Subir foto")
            }
        }

        if (imageBase64 == null) {
            Text("Portada sugerida si no subes foto:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("tile" to "Acabados", "renovation" to "Obra", "tools" to "Planos").forEach { (key, lbl) ->
                    FilterChip(
                        selected = showcaseKey == key,
                        onClick = { showcaseKey = key },
                        label = { Text(lbl) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                onPublish(
                    postType,
                    title.trim(),
                    description.trim(),
                    trade,
                    priceText.toDoubleOrNull()?.takeIf { it > 0 },
                    showcaseKey,
                    imageBase64,
                )
            },
            enabled = title.trim().length >= 4 && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_post_button"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Publicar en el feed")
        }
    }
}

@Composable
fun QuickQuoteRequestDialog(
    targetName: String,
    defaultTrade: String,
    defaultTitle: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (title: String, description: String, photoBase64: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(defaultTitle) }
    var description by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToBase64(context, uri)?.let { photoBase64 = it }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solicitar cotización a $targetName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Rubro: $defaultTrade. Tu dirección exacta permanecerá oculta hasta que apruebes una cotización.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título breve") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe el problema o lo que necesitas") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quote_request_desc_input"),
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (photoBase64 != null) "Foto adjunta" else "Adjuntar foto del problema")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 3 && description.trim().length >= 5 && !isBusy,
                onClick = { onSubmit(title.trim(), description.trim(), photoBase64) },
                modifier = Modifier.testTag("confirm_quote_request_button"),
            ) {
                Text("Enviar solicitud")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
