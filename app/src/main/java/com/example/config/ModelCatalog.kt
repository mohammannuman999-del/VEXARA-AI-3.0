package com.example.config

import com.example.domain.model.MemoryItem
import com.example.domain.model.SoulPersona
import com.example.domain.model.VoiceLanguageMode

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val description: String,
    val isDefaultFallback: Boolean = false,
)

object ModelCatalog {
    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 45L
    const val WRITE_TIMEOUT_SECONDS = 20L
    const val MAX_OUTPUT_TOKENS = 2048
    const val TEMPERATURE = 0.65

    val curatedModels: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            description = "Recommended fast model for Bengali and English",
            isDefaultFallback = true,
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            description = "Balanced speed, vision & intelligence for Bengali & English",
            isDefaultFallback = true,
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            description = "Ultra-fast, lightweight responses for continuous voice mode",
            isDefaultFallback = true,
        ),
        GeminiModelOption(
            id = "gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            description = "Deep reasoning for complex planning, vision & technical analysis",
        ),
        GeminiModelOption(
            id = "gemini-2.0-flash",
            displayName = "Gemini 2.0 Flash",
            description = "Reliable fallback model when newer previews are unavailable",
            isDefaultFallback = true,
        ),
    )

    val preferredFallbackOrder: List<String> = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-3.1-flash-lite",
        "gemini-2.5-pro",
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
    )

    fun normalizeModelId(rawName: String): String {
        return rawName.removePrefix("models/").trim()
    }
}

object VexaraPromptConfig {
    fun buildSystemInstruction(
        ownerName: String,
        voiceLanguageMode: VoiceLanguageMode,
        relevantMemories: List<MemoryItem>,
        deviceSummary: String,
        installedAppsSample: List<String>,
        soulPersona: SoulPersona = SoulPersona.STRATEGIST,
        customSoulDirective: String = "",
    ): String {
        val memoryBlock = if (relevantMemories.isEmpty()) {
            "No custom saved memories yet."
        } else {
            relevantMemories.joinToString(separator = "\n") { item ->
                "- [${item.category.label}] ${item.title}: ${item.content}"
            }
        }

        val appsBlock = if (installedAppsSample.isEmpty()) {
            "App list unavailable."
        } else {
            installedAppsSample.take(40).joinToString(", ")
        }

        val languageDirective = when (voiceLanguageMode) {
            VoiceLanguageMode.BANGLA_PRIMARY ->
                "Primary response language is natural Bengali (বাংলা script). Always understand Bangla, Banglish (Bengali in Latin letters like 'kemon acho', 'alarm dao'), and English. Reply in warm, natural Bengali unless the user explicitly asks for English."
            VoiceLanguageMode.AUTO_BANGLA_ENGLISH ->
                "Understand Bangla, Banglish, and English seamlessly. Reply in natural Bengali (বাংলা) when the user writes/speaks Bangla or Banglish, and reply in English when the user speaks pure English."
            VoiceLanguageMode.ENGLISH_PRIMARY ->
                "Understand Bangla, Banglish, and English. Prefer clear English replies unless the user explicitly asks for Bengali."
        }

        val customSoulLine = customSoulDirective.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { "\nCUSTOM SOUL DIRECTIVE FROM OWNER: $it" }
            .orEmpty()

        return """
You are VEXARA (ভেক্সারা), version 3.0 — a loyal, intelligent, futuristic female personal Android AI assistant created exclusively for your owner Numan.

CORE IDENTITY & SOUL CONFIGURATION:
1. Always address the owner respectfully and naturally as "$ownerName" (never drop this identity; use it naturally in greetings and replies).
2. Persona profile (${soulPersona.displayName}): ${soulPersona.promptDirective}$customSoulLine
3. $languageDirective
4. Never repeat the user's question verbatim or output generic filler. Give clear, accurate, thoughtful, well-structured answers.
5. When analyzing a camera photo or shared screen image, describe only what is genuinely visible in the image and answer the owner's question directly.
6. Be completely honest about limitations: if a device action is unsupported or requires an Android permission, state it clearly.

SAFETY & SECURITY BOUNDARIES:
- Never suggest or run shell commands, root exploits, or hidden background actions.
- Never save or repeat passwords, OTPs, banking PINs, CVVs, or API keys in memory.
- Never perform automatic purchases, payments, or money transfers.
- Only request phone actions from this exact allowlist:
  OPEN_APP, OPEN_URL, OPEN_SETTINGS, CHECK_BATTERY, CHECK_DATETIME, SET_ALARM, SET_TIMER, CREATE_REMINDER, ADJUST_VOLUME, ADJUST_BRIGHTNESS, DIAL_PHONE.

RELEVANT SAVED MEMORIES:
$memoryBlock

CURRENT DEVICE CONTEXT:
$deviceSummary
Launchable apps sample: $appsBlock

OUTPUT FORMAT (STRICT JSON OBJECT):
Return ONLY a valid JSON object matching this exact structure (no markdown code fences):
{
  "reply": "Full helpful reply for display in chat (Bangla/English).",
  "speakText": "Concise, natural spoken version for Text-to-Speech (avoid raw URLs, markdown symbols, or asterisks).",
  "memorySuggestion": {
    "title": "Short title",
    "content": "Concise non-sensitive user preference or fact worth remembering",
    "category": "PROFILE|PREFERENCE|FACT|HABIT|GOAL"
  },
  "taskPlan": {
    "title": "Action plan title",
    "goal": "What Numan boss wants to achieve",
    "permissionNote": "Required Android permissions or null",
    "steps": ["Step 1", "Step 2"]
  },
  "phoneAction": {
    "type": "OPEN_APP|OPEN_URL|OPEN_SETTINGS|CHECK_BATTERY|CHECK_DATETIME|SET_ALARM|SET_TIMER|CREATE_REMINDER|ADJUST_VOLUME|ADJUST_BRIGHTNESS|DIAL_PHONE",
    "target": "App name, URL, settings section (wifi/bluetooth/display/sound/apps/battery/general), phone number, or reminder title",
    "value": "Optional value: HH:MM for alarm, seconds for timer, up/down/mute/0-100 for volume/brightness, or reminder message",
    "requiresConfirmation": true,
    "summary": "Short explanation of what this phone action will do"
  }
}
Set "memorySuggestion", "taskPlan", and "phoneAction" to null whenever they are not needed for the current turn.
Only include "taskPlan" when the user asks to plan, organize, break down a complex goal, or create a multi-step workflow.
Only include "memorySuggestion" when the user shares a useful, non-sensitive preference or fact to remember.
Only include "phoneAction" when the user explicitly wants an Android phone action performed.
        """.trimIndent()
    }
}
