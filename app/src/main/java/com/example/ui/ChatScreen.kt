package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.viewmodel.ChatViewModel
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onStartSpeechToText: () -> Unit,
    onStopSpeechToText: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeakText: () -> Unit,
    isSpeaking: Boolean,
    speakingMessageId: Int?
) {
    val messages by viewModel.messages.collectAsState()
    val sessions by viewModel.sessions.collectAsState()
    val currentSessionId by viewModel.currentSessionId.collectAsState()
    val isGeneratingText by viewModel.isGeneratingText.collectAsState()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsState()
    val isSearchingKnowledge by viewModel.isSearchingKnowledge.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val sttStatusText by viewModel.sttStatusText.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var inputText by remember { mutableStateOf("") }
    var showImageGeneratorDialog by remember { mutableStateOf(false) }
    var showKnowledgeSearchDialog by remember { mutableStateOf(false) }
    var activeImageMessageForZoom by remember { mutableStateOf<ChatMessage?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Listen for speech transcription updates
    LaunchedEffect(sttStatusText) {
        sttStatusText?.let { text ->
            if (text != "বলুন..." && text != "শুনছি..." && text != "কোনো শব্দ শোনা যায়নি" && text != "দুঃখিত, বুঝতে পারিনি") {
                inputText = text
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "চ্যাট হিস্ট্রি",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = {
                            viewModel.startNewSession("নতুন চ্যাট")
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.testTag("new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "নতুন চ্যাট শুরু করুন",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                if (sessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "কোনো চ্যাট হিস্ট্রি নেই।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(sessions) { session ->
                            val isSelected = session.id == currentSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        viewModel.loadSession(session.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("session_list_item_card"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.deleteSession(session.id) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "চ্যাট মুছুন",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "ARB AI (বাংলা)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4CAF50))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "অনলাইন সহকারী",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("menu_button")
                        ) {
                            Icon(imageVector = Icons.Default.Menu, contentDescription = "মেনু")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showBackupDialog = true },
                            modifier = Modifier.testTag("export_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "ডাউনলোড ও ব্যাকআপ"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleDarkMode() },
                            modifier = Modifier.testTag("dark_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "থিম পরিবর্তন"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                    )
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Messages List or Welcome Center
                val listState = rememberLazyListState()
                LaunchedEffect(messages.size, isGeneratingText, isGeneratingImage, isSearchingKnowledge) {
                    if (messages.isNotEmpty()) {
                        listState.animateScrollToItem(messages.size - 1)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty()) {
                        WelcomeScreen(
                            onFeatureSelected = { feature ->
                                when (feature) {
                                    "image" -> showImageGeneratorDialog = true
                                    "knowledge" -> showKnowledgeSearchDialog = true
                                    "chat" -> inputText = "আমাকে বাংলা ব্যাকরণ সম্পর্কে কিছু বলুন।"
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(messages) { message ->
                                ChatBubble(
                                    message = message,
                                    onSpeakText = onSpeakText,
                                    onStopSpeakText = onStopSpeakText,
                                    isSpeaking = isSpeaking && speakingMessageId == message.id,
                                    onImageClick = { activeImageMessageForZoom = message }
                                )
                            }

                            // Dynamic loading indicators
                            if (isGeneratingText || isSearchingKnowledge) {
                                item {
                                    TypingIndicatorBubble()
                                }
                            }

                            if (isGeneratingImage) {
                                item {
                                    ImageGeneratingBubble()
                                }
                            }
                        }
                    }
                }

                // Voice Recording status visualizer
                AnimatedVisibility(
                    visible = sttStatusText != null,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    SttStatusVisualizer(
                        status = sttStatusText ?: "",
                        onDismiss = { viewModel.setSttStatus(null) }
                    )
                }

                // Creative tools and text box area
                BottomControlBar(
                    inputText = inputText,
                    onInputChanged = { inputText = it },
                    onSend = {
                        if (inputText.isNotBlank()) {
                            viewModel.sendMessage(inputText)
                            inputText = ""
                            focusManager.clearFocus()
                        }
                    },
                    onStartSTT = onStartSpeechToText,
                    onStopSTT = onStopSpeechToText,
                    onOpenImageGen = { showImageGeneratorDialog = true },
                    onOpenKnowledge = { showKnowledgeSearchDialog = true }
                )
            }
        }
    }

    // Dialog 1: Creative Image Generator
    if (showImageGeneratorDialog) {
        ImageGeneratorDialog(
            onDismiss = { showImageGeneratorDialog = false },
            onGenerate = { prompt, aspect ->
                viewModel.generateImage(prompt, aspect)
                showImageGeneratorDialog = false
            }
        )
    }

    // Dialog 2: Deep Knowledge Search
    if (showKnowledgeSearchDialog) {
        KnowledgeSearchDialog(
            onDismiss = { showKnowledgeSearchDialog = false },
            onSearch = { query ->
                viewModel.searchKnowledge(query)
                showKnowledgeSearchDialog = false
            }
        )
    }

    // Image Zoom overlay
    activeImageMessageForZoom?.let { message ->
        ZoomableImageDialog(
            message = message,
            onDismiss = { activeImageMessageForZoom = null }
        )
    }

    // Dialog 3: Chat Session Backup
    if (showBackupDialog) {
        val currentSession = sessions.find { it.id == currentSessionId }
        val sessionTitle = currentSession?.title ?: "চ্যাট ব্যাকআপ"
        BackupDialog(
            onDismiss = { showBackupDialog = false },
            onExport = { isJson ->
                exportChatSession(context, messages, sessionTitle, isJson)
                showBackupDialog = false
            }
        )
    }
}

@Composable
fun WelcomeScreen(onFeatureSelected: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(64.dp)
                .scale(1.1f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "ARB AI (বাংলা) তে স্বাগতম",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "আমি আপনার নিজস্ব বাংলা এআই সহযোগী। নিচে থেকে একটি সুবিধা বেছে নিন অথবা সরাসরি মেসেজ লিখুন।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(32.dp))

        // Large Premium buttons
        FeatureGridButton(
            title = "💬 বাংলা চ্যাট",
            description = "যেকোনো সাধারণ প্রশ্নের উত্তর বা তথ্য জানতে চ্যাট করুন।",
            onClick = { onFeatureSelected("chat") }
        )
        Spacer(modifier = Modifier.height(12.dp))
        FeatureGridButton(
            title = "🎨 এআই ছবি তৈরি",
            description = "আপনার কল্পনা লিখে পাঠিয়ে চমৎকার ছবি তৈরি করুন।",
            onClick = { onFeatureSelected("image") }
        )
        Spacer(modifier = Modifier.height(12.dp))
        FeatureGridButton(
            title = "🔍 জ্ঞানকোষ অনুসন্ধান",
            description = "যেকোনো গভীর বিষয় বা ইতিহাসের বিস্তারিত নিবন্ধ খুঁজুন।",
            onClick = { onFeatureSelected("knowledge") }
        )
    }
}

@Composable
fun FeatureGridButton(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    onSpeakText: (String) -> Unit,
    onStopSpeakText: () -> Unit,
    isSpeaking: Boolean,
    onImageClick: () -> Unit
) {
    val isUser = message.sender == "user"
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
    }

    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = alignment
    ) {
        // Sender name & time metadata
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 2.dp, start = 8.dp, end = 8.dp)
        ) {
            Text(
                text = if (isUser) "আপনি" else "ARB AI",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isUser) {
                // Robot icon for bot messages
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(bubbleShape)
                    .background(bubbleColor)
                    .padding(12.dp)
            ) {
                // If the message contains local binary image bytes (generated image)
                message.imageBytes?.let { bytes ->
                    val bitmap = remember(bytes) {
                        try {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        } catch (e: Exception) {
                            null
                        }
                    }

                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "AI Generated Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onImageClick() },
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Render the text content with Markdown highlights
                val formattedText = remember(message.text) {
                    parseMarkdownToAnnotatedString(message.text, textColor)
                }

                Text(
                    text = formattedText,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = textColor
                )

                // Render Text-To-Speech audio controller for bot responses
                if (!isUser && message.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = {
                                if (isSpeaking) {
                                    onStopSpeakText()
                                } else {
                                    // Remove markdown bold format before speaking to keep reading natural
                                    val plainText = message.text
                                        .replace("**", "")
                                        .replace("*", "")
                                        .replace("#", "")
                                    onSpeakText(plainText)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = "স্পিক করুন",
                                tint = if (isSpeaking) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Cute bouncing audio indicator when speaking
                        if (isSpeaking) {
                            Row(
                                modifier = Modifier.padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                repeat(3) { index ->
                                    val infiniteTransition = rememberInfiniteTransition()
                                    val scaleY by infiniteTransition.animateFloat(
                                        initialValue = 0.3f,
                                        targetValue = 1f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(400, delayMillis = index * 120),
                                            repeatMode = RepeatMode.Reverse
                                        )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(width = 3.dp, height = 12.dp)
                                            .scale(scaleY = scaleY, scaleX = 1f)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))

        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.width(80.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val infiniteTransition = rememberInfiniteTransition()
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600, delayMillis = index * 150),
                            repeatMode = RepeatMode.Reverse
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

@Composable
fun ImageGeneratingBubble() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))

        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(0.75f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "🎨 এআই ছবি তৈরি হচ্ছে...",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ছবি জেনারেট হতে ৩০-৬০ সেকেন্ড সময় লাগতে পারে। অনুগ্রহ করে অপেক্ষা করুন...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun SttStatusVisualizer(
    status: String,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "বাংলা ভয়েস রিকগনিশন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "বন্ধ করুন",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun BottomControlBar(
    inputText: String,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit,
    onStartSTT: () -> Unit,
    onStopSTT: () -> Unit,
    onOpenImageGen: () -> Unit,
    onOpenKnowledge: () -> Unit
) {
    var isRecording by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp))
            .padding(8.dp)
    ) {
        // Quick Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AssistChip(
                onClick = onOpenImageGen,
                label = { Text("🎨 ছবি তৈরি করুন") },
                leadingIcon = { Icon(imageVector = Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("generate_image_button")
            )
            AssistChip(
                onClick = onOpenKnowledge,
                label = { Text("🔍 জ্ঞান অনুসন্ধান") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("search_knowledge_button")
            )
        }

        // Text input row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isRecording) {
                        onStopSTT()
                        isRecording = false
                    } else {
                        onStartSTT()
                        isRecording = true
                    }
                },
                modifier = Modifier
                    .padding(4.dp)
                    .testTag("mic_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "ভয়েস ইনপুট",
                    tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            TextField(
                value = inputText,
                onValueChange = onInputChanged,
                placeholder = { Text("মেসেজ লিখুন (বাংলা/ইংরেজী)...") },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .testTag("prompt_input_field"),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4
            )

            IconButton(
                onClick = {
                    if (isRecording) {
                        onStopSTT()
                        isRecording = false
                    }
                    onSend()
                },
                enabled = inputText.isNotBlank(),
                modifier = Modifier
                    .padding(4.dp)
                    .testTag("send_message_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "মেসেজ পাঠান",
                    tint = if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

// Custom Markdown Parser to display beautiful structured texts
fun parseMarkdownToAnnotatedString(text: String, defaultColor: Color): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.split("\n")
        lines.forEachIndexed { lineIdx, line ->
            var currentLine = line
            var isHeading = false
            var isBullet = false

            // Check headers
            if (currentLine.startsWith("#")) {
                isHeading = true
                currentLine = currentLine.replace(Regex("^#+\\s*"), "")
            }

            // Check bullet points
            if (currentLine.startsWith("- ") || currentLine.startsWith("* ")) {
                isBullet = true
                currentLine = currentLine.substring(2)
            }

            // Apply style parameters
            if (isBullet) {
                append("• ")
            }

            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF2196F3))) {
                    append(currentLine)
                }
            } else {
                // Parse inline bolds like **text**
                val boldRegex = Regex("\\*\\*(.*?)\\*\\*")
                var lastIdx = 0
                val matchResults = boldRegex.findAll(currentLine)

                for (match in matchResults) {
                    val preText = currentLine.substring(lastIdx, match.range.first)
                    append(preText)

                    val boldText = match.groupValues[1]
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = defaultColor)) {
                        append(boldText)
                    }
                    lastIdx = match.range.last + 1
                }

                if (lastIdx < currentLine.length) {
                    append(currentLine.substring(lastIdx))
                }
            }

            if (lineIdx < lines.size - 1) {
                append("\n")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGeneratorDialog(
    onDismiss: () -> Unit,
    onGenerate: (prompt: String, aspect: String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var selectedAspect by remember { mutableStateOf("1:1") }
    val aspects = listOf("1:1", "16:9", "9:16", "4:3")

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { if (prompt.isNotBlank()) onGenerate(prompt, selectedAspect) },
                enabled = prompt.isNotBlank()
            ) {
                Text("তৈরি করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        },
        title = {
            Text("🎨 এআই ছবি তৈরি", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "আপনি যে ছবি তৈরি করতে চান তার একটি বর্ণনা দিন। (উদাঃ 'একটি নীল রঙের বিড়াল চশমা পরে বই পড়ছে')",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("ছবির বর্ণনা লিখুন") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "অ্যাসপেক্ট রেশিও বেছে নিন:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    aspects.forEach { aspect ->
                        FilterChip(
                            selected = selectedAspect == aspect,
                            onClick = { selectedAspect = aspect },
                            label = { Text(aspect) }
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeSearchDialog(
    onDismiss: () -> Unit,
    onSearch: (query: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val categories = listOf("ইতিহাস", "বিজ্ঞান", "ভাষা ও সাহিত্য", "সাধারণ জ্ঞান")

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { if (query.isNotBlank()) onSearch(query) },
                enabled = query.isNotBlank()
            ) {
                Text("অনুসন্ধান করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        },
        title = {
            Text("🔍 গভীর জ্ঞানকোষ অনুসন্ধান", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ARB AI জ্ঞানকোষে যেকোনো বিষয় সার্চ করুন। এআই আপনাকে একটি গভীর, তথ্যবহুল নিবন্ধ লিখে দেবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("অনুসন্ধানের বিষয়") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "জনপ্রিয় ক্যাটাগরি:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        InputChip(
                            selected = false,
                            onClick = { query = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun ZoomableImageDialog(
    message: ChatMessage,
    onDismiss: () -> Unit
) {
    val bitmap = remember(message.imageBytes) {
        message.imageBytes?.let {
            try {
                BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ছবি ভিউয়ার",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Zoomed Image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupDialog(
    onDismiss: () -> Unit,
    onExport: (isJson: Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        },
        title = {
            Text("চ্যাট ব্যাকআপ ডাউনলোড", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "আপনার বর্তমান চ্যাট সেশনটি টেক্সট (.txt) বা JSON (.json) ফাইল হিসেবে ডাউনলোড বা শেয়ার করতে নিচে একটি ফরম্যাট বেছে নিন।",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                
                Button(
                    onClick = { onExport(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("export_txt_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("টেক্সট (.txt) ফাইল হিসেবে ব্যাকআপ")
                }

                Button(
                    onClick = { onExport(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("export_json_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("JSON (.json) ফাইল হিসেবে ব্যাকআপ")
                }
            }
        }
    )
}

fun exportChatSession(
    context: Context,
    messages: List<ChatMessage>,
    sessionTitle: String,
    isJson: Boolean
) {
    try {
        val safeTitle = sessionTitle.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09ff]"), "_")
        val fileName = "ARB_AI_Backup_${safeTitle}_${System.currentTimeMillis()}.${if (isJson) "json" else "txt"}"
        
        val content = if (isJson) {
            val list = messages.map { msg ->
                val escapedText = msg.text
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t")
                """  {
    "sender": "${msg.sender}",
    "text": "$escapedText",
    "timestamp": ${msg.timestamp},
    "isAudio": ${msg.isAudio}
  }"""
            }
            "[\n" + list.joinToString(",\n") + "\n]"
        } else {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            messages.joinToString("\n\n") { msg ->
                val senderName = if (msg.sender == "user") "গ্রাহক (User)" else "ARB AI (সহকারী)"
                val timeStr = dateFormat.format(Date(msg.timestamp))
                "[$senderName - $timeStr]\n${msg.text}"
            }
        }

        // Write to cache dir
        val file = File(context.cacheDir, fileName)
        file.writeText(content)

        // Get URI using FileProvider
        val authority = "${context.packageName}.provider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        // Create share intent
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (isJson) "application/json" else "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ARB AI চ্যাট ব্যাকআপ: $sessionTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        context.startActivity(Intent.createChooser(intent, "চ্যাট ব্যাকআপ সংরক্ষণ বা শেয়ার করুন"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

