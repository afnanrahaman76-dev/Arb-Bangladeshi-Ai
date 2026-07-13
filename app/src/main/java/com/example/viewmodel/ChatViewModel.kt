package com.example.viewmodel

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.Content
import com.example.api.GenerateContentRequest
import com.example.api.GenerationConfig
import com.example.api.ImageConfig
import com.example.api.Part
import com.example.api.RetrofitClient
import com.example.data.ChatMessage
import com.example.data.ChatRepository
import com.example.data.ChatSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class ChatViewModel(
    application: Application,
    private val repository: ChatRepository
) : AndroidViewModel(application) {

    private val _currentSessionId = MutableStateFlow<String?>(null)
    val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _isGeneratingText = MutableStateFlow(false)
    val isGeneratingText: StateFlow<Boolean> = _isGeneratingText.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _isSearchingKnowledge = MutableStateFlow(false)
    val isSearchingKnowledge: StateFlow<Boolean> = _isSearchingKnowledge.asStateFlow()

    private val _isDarkMode = MutableStateFlow(true) // Default to dark mode for modern visual style
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _sttStatusText = MutableStateFlow<String?>(null)
    val sttStatusText: StateFlow<String?> = _sttStatusText.asStateFlow()

    val sessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<ChatMessage>> = _currentSessionId
        .flatMapLatest { sessionId ->
            if (sessionId != null) {
                repository.getMessagesForSession(sessionId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Automatically start or restore latest session on start
        viewModelScope.launch {
            repository.allSessions.collect { sessionList ->
                if (_currentSessionId.value == null) {
                    if (sessionList.isNotEmpty()) {
                        _currentSessionId.value = sessionList.first().id
                    } else {
                        startNewSession("স্বাগতম চ্যাট")
                    }
                }
            }
        }
    }

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    fun startNewSession(title: String) {
        val newId = UUID.randomUUID().toString()
        viewModelScope.launch(Dispatchers.IO) {
            val session = ChatSession(id = newId, title = title)
            repository.insertSession(session)
            _currentSessionId.value = newId
            
            // Insert a friendly intro greeting from ARB AI
            val welcomeMsg = ChatMessage(
                sessionId = newId,
                sender = "bot",
                text = "আসসালামু আলাইকুম! আমি **ARB AI (Bangla)**। আপনাকে কীভাবে সাহায্য করতে পারি? আপনি আমার সাথে যেকোনো বিষয়ে বাংলা বা ইংরেজিতে চ্যাট করতে পারেন, ছবি তৈরি করতে পারেন, কিংবা কোনো গভীর তথ্য অনুসন্ধান করতে পারেন। \n\n*নিচে কিছু সুবিধা দেওয়া হলো:*\n- 💬 **সাধারণ চ্যাট করুন**\n- 🎨 **ছবি তৈরি করুন** (উদা: 'একটি রোবট ফুটবল খেলছে')\n- 🔍 **জ্ঞান অনুসন্ধান করুন** (যেকোনো তথ্য জানতে)"
            )
            repository.insertMessage(welcomeMsg)
        }
    }

    fun loadSession(sessionId: String) {
        _currentSessionId.value = sessionId
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(sessionId)
            if (_currentSessionId.value == sessionId) {
                _currentSessionId.value = null
            }
        }
    }

    fun setSttStatus(status: String?) {
        _sttStatusText.value = status
    }

    // Standard Message Sending
    fun sendMessage(text: String) {
        val sessionId = _currentSessionId.value ?: return
        if (text.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            // Save user message
            val userMsg = ChatMessage(sessionId = sessionId, sender = "user", text = text)
            repository.insertMessage(userMsg)

            _isGeneratingText.value = true

            // Retrieve history of current conversation to provide context
            val currentMessages = repository.getMessagesForSession(sessionId).stateIn(viewModelScope).value
            val apiContents = currentMessages.takeLast(10).map { msg ->
                Content(parts = listOf(Part(text = msg.text)))
            }

            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    throw IllegalStateException("Gemini API key is not configured. Please add GEMINI_API_KEY to the Secrets panel in AI Studio.")
                }

                val systemInstructionText = "You are ARB AI (Bangla), a highly intelligent, premium, friendly and advanced AI digital assistant developed to help people. You must respond in the Bangla language unless asked otherwise. Your replies should be beautifully formatted using bold headings, bullet points, and neat paragraphs. Be extremely polite, respectful, and culturally appropriate to Bangladesh and Bengali speakers."
                val request = GenerateContentRequest(
                    contents = apiContents,
                    systemInstruction = Content(parts = listOf(Part(text = systemInstructionText)))
                )

                val response = RetrofitClient.service.generateContent("gemini-3.5-flash", apiKey, request)
                val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: "আমি দুঃখিত, আমি এই অনুরোধটি বুঝতে পারিনি। অনুগ্রহ করে আবার চেষ্টা করুন।"

                val botMsg = ChatMessage(sessionId = sessionId, sender = "bot", text = responseText)
                repository.insertMessage(botMsg)

                // Dynamically update session title based on the first query
                if (currentMessages.size <= 2) {
                    val summaryTitle = if (text.length > 25) text.take(22) + "..." else text
                    repository.updateSessionTitle(sessionId, summaryTitle)
                }

            } catch (e: Exception) {
                val errorMsg = ChatMessage(
                    sessionId = sessionId,
                    sender = "bot",
                    text = "দুঃখিত, তথ্য আনতে সমস্যা হয়েছে। \n\n*ত্রুটির বিবরণ:* ${e.localizedMessage ?: "নেটওয়ার্ক কানেকশন নেই বা এপিআই কী সেট করা নেই।"}"
                )
                repository.insertMessage(errorMsg)
            } finally {
                _isGeneratingText.value = false
            }
        }
    }

    // Creative Image Generation using gemini-2.5-flash-image
    fun generateImage(prompt: String, aspectRatio: String = "1:1") {
        val sessionId = _currentSessionId.value ?: return
        if (prompt.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            val userMsg = ChatMessage(sessionId = sessionId, sender = "user", text = "ছবি তৈরি করুন: \"$prompt\" ($aspectRatio)")
            repository.insertMessage(userMsg)

            _isGeneratingImage.value = true

            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    throw IllegalStateException("Gemini API key is not configured. Please add GEMINI_API_KEY to the Secrets panel.")
                }

                val request = GenerateContentRequest(
                    contents = listOf(
                        Content(parts = listOf(Part(text = prompt)))
                    ),
                    generationConfig = GenerationConfig(
                        responseModalities = listOf("TEXT", "IMAGE"),
                        imageConfig = ImageConfig(aspectRatio = aspectRatio, imageSize = "1K")
                    )
                )

                val response = RetrofitClient.service.generateContent("gemini-2.5-flash-image", apiKey, request)
                val parts = response.candidates?.firstOrNull()?.content?.parts

                var base64Data: String? = null
                var mimeType = "image/jpeg"

                parts?.forEach { part ->
                    if (part.inlineData != null) {
                        base64Data = part.inlineData.data
                        mimeType = part.inlineData.mimeType
                    }
                }

                if (base64Data != null) {
                    val imageBytes = Base64.decode(base64Data, Base64.DEFAULT)
                    val botMsg = ChatMessage(
                        sessionId = sessionId,
                        sender = "bot",
                        text = "আপনার জন্য ছবিটি সফলভাবে তৈরি করা হয়েছে! ✨",
                        imageBytes = imageBytes
                    )
                    repository.insertMessage(botMsg)
                } else {
                    val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                        ?: "ছবিটি সরাসরি পাওয়া যায়নি।"
                    val botMsg = ChatMessage(
                        sessionId = sessionId,
                        sender = "bot",
                        text = "ছবি তৈরি করা যায়নি। মডেল টেক্সট উত্তর দিয়েছে:\n\n$responseText"
                    )
                    repository.insertMessage(botMsg)
                }

            } catch (e: Exception) {
                val errorMsg = ChatMessage(
                    sessionId = sessionId,
                    sender = "bot",
                    text = "ছবি তৈরিতে সমস্যা হয়েছে। \n\n*ত্রুটির বিবরণ:* ${e.localizedMessage ?: "নেটওয়ার্ক ত্রুটি বা এপিআই কী সংক্রান্ত সমস্যা।"}"
                )
                repository.insertMessage(errorMsg)
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    // Knowledge Search with special encyclopedic prompt instructions
    fun searchKnowledge(query: String) {
        val sessionId = _currentSessionId.value ?: return
        if (query.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            val userMsg = ChatMessage(sessionId = sessionId, sender = "user", text = "জ্ঞান অনুসন্ধান: \"$query\"")
            repository.insertMessage(userMsg)

            _isSearchingKnowledge.value = true

            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    throw IllegalStateException("Gemini API key is not configured. Please add GEMINI_API_KEY to the Secrets panel.")
                }

                val systemInstructionText = "You are ARB AI (Bangla) acting in Search Knowledge mode. Your goal is to write a highly informative, detailed, encyclopedic, well-structured article about the queried topic in Bangla. Break down the answer with clear headings, subheadings, key facts, and historic or scientific details. Use clean markdown visual formatting."
                
                val request = GenerateContentRequest(
                    contents = listOf(
                        Content(parts = listOf(Part(text = "Please write a comprehensive, encyclopedic article about: $query")))
                    ),
                    systemInstruction = Content(parts = listOf(Part(text = systemInstructionText)))
                )

                val response = RetrofitClient.service.generateContent("gemini-3.5-flash", apiKey, request)
                val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?: "কোনো তথ্য খুঁজে পাওয়া যায়নি।"

                val botMsg = ChatMessage(
                    sessionId = sessionId,
                    sender = "bot",
                    text = "🔍 **ARB জ্ঞান ভাণ্ডার অনুসন্ধান ফলাফল:** \n\n$responseText"
                )
                repository.insertMessage(botMsg)

            } catch (e: Exception) {
                val errorMsg = ChatMessage(
                    sessionId = sessionId,
                    sender = "bot",
                    text = "তথ্য অনুসন্ধানে সমস্যা হয়েছে। \n\n*ত্রুটির বিবরণ:* ${e.localizedMessage ?: "সংযোগ সমস্যা।"}"
                )
                repository.insertMessage(errorMsg)
            } finally {
                _isSearchingKnowledge.value = false
            }
        }
    }
}
