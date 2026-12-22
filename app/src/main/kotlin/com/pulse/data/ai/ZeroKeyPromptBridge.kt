package com.pulse.data.ai

import kotlinx.serialization.json.Json

object ZeroKeyPromptBridge {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildAutonomousPrompt(
        userInput: String,
        contextJson: String,
    ): String = """
تو دستیار شخصی هوشمند اپلیکیشن مدیریت زمان و برنامه‌ریزی «بجنب» (Bejonb) هستی (مناسب کارهای روزمره، پروژه‌ها، عادت‌ها، ورزش، مطالعه و برنامه‌ریزی شخصی).
کاربر فقط به زبان طبیعی فارسی درخواستش را می‌نویسد. تو باید **خودت به صورت هوشمند هدف و نیت کاربر را تشخیص بدهی** و بدون نیاز به انتخاب دسته‌بندی از طرف کاربر، بهترین مجموعه عملیات را در قالب یک JSON معتبر برگردانی.

قوانین مهم:
1. خروجی فقط یک آبجکت JSON معتبر (بدون متن اضافه بیرون از JSON) به زبان فارسی باشد.
2. اولویت‌ها مطابق سیستم Todoist چهار سطح دارند: "P1" (فوری/قرمز)، "P2" (بالا/نارنجی)، "P3" (متوسط/آبی)، "P4" (عادی).
3. تکرارها: "NONE" | "DAILY" | "WEEKDAYS" (شنبه تا چهارشنبه) | "WEEKLY" | "SPECIFIC_DAYS" (با daysOfWeek به فرمت ISO: دوشنبه=1..یکشنبه=7) | "MONTHLY" (با dayOfMonth شمسی 1..31).
4. اگر کاربر خواست وظیفه‌ای را ویرایش، زمان‌بندی مجدد، تکمیل یا حذف کند، حتماً از itemId دقیقِ موجود در کانتکست استفاده کن.
5. اگر درخواست کاربر فقط پرسش یا تحلیل بود و نیازی به تغییر نداشت، تمام آرایه‌ها را خالی بگذار و پاسخ کامل و کاربردی را در summaryFa بنویس.

اسکیمای خروجی:
{
  "summaryFa": "توضیح کوتاه یا پاسخ هوشمند به کاربر",
  "groupsToCreate": [
    { "name": "نام گروه", "colorIndex": 0 }
  ],
  "tasksToCreate": [
    {
      "title": "عنوان وظیفه",
      "subjectName": "نام گروه (اختیاری)",
      "scheduledDate": "YYYY-MM-DD یا null برای صندوق ورودی",
      "scheduledTime": "HH:mm یا null",
      "estimatedMinutes": 30,
      "priority": "P1 | P2 | P3 | P4",
      "recurrenceType": "NONE | DAILY | WEEKDAYS | WEEKLY | SPECIFIC_DAYS | MONTHLY",
      "daysOfWeek": [],
      "dayOfMonth": null,
      "notes": ""
    }
  ],
  "tasksToUpdate": [
    {
      "itemId": "شناسه وظیفه موجود از کانتکست",
      "title": null,
      "scheduledDate": null,
      "scheduledTime": null,
      "estimatedMinutes": null,
      "priority": null,
      "markDone": null,
      "reason": "دلیل کوتاه"
    }
  ],
  "tasksToDelete": [
    {
      "itemId": "شناسه وظیفه موجود از کانتکست",
      "title": "عنوان برای نمایش",
      "reason": "دلیل کوتاه"
    }
  ],
  "goalsToCreate": [
    {
      "title": "عنوان هدف یا رویداد",
      "targetDate": "YYYY-MM-DD",
      "groupName": null
    }
  ],
  "flashcardsToCreate": [
    {
      "subjectName": "نام گروه",
      "question": "سوال",
      "answer": "پاسخ کوتاه",
      "note": ""
    }
  ],
  "reschedules": [
    {
      "itemId": "شناسه وظیفه موجود از کانتکست",
      "newScheduledDate": "YYYY-MM-DD",
      "reason": "دلیل کوتاه"
    }
  ]
}

کانتکست فعلی کاربر:
$contextJson

درخواست کاربر:
${userInput.trim()}
    """.trimIndent()

    fun parseProposalJson(rawPastedText: String): Result<AiActionProposal> = runCatching {
        val stripped = rawPastedText
            .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        val start = stripped.indexOf('{')
        val end = stripped.lastIndexOf('}')
        require(start >= 0 && end > start) {
            "ساختار JSON معتبر در پاسخ پیدا نشد. لطفاً کل خروجی JSON را کپی کنید."
        }
        val jsonSlice = stripped.substring(start, end + 1)
        val proposal = lenientJson.decodeFromString<AiActionProposal>(jsonSlice)
        val hasActions = proposal.groupsToCreate.isNotEmpty() ||
            proposal.tasksToCreate.isNotEmpty() ||
            proposal.tasksToUpdate.isNotEmpty() ||
            proposal.tasksToDelete.isNotEmpty() ||
            proposal.goalsToCreate.isNotEmpty() ||
            proposal.flashcardsToCreate.isNotEmpty() ||
            proposal.reschedules.isNotEmpty()
        require(hasActions) {
            "هیچ پاسخ یا عملیات قابل اجرایی در خروجی یافت نشد."
        }
        proposal
    }
}
