package com.mivqo.ai

import android.content.Context
import java.util.Locale
import java.util.UUID

/** Malayalam reminder and money commands handled fully on-device. */
object LocalCommandHandler {
    fun handle(context: Context, raw: String): String? {
        val text = raw.trim()
        val lower = text.lowercase(Locale("ml", "IN"))
        val multiTimeRegex = Regex("""(?:(രാവിലെ|ഉച്ചയ്ക്ക്|വൈകിട്ട്|വൈകുന്നേരം|രാത്രി)\s*)?(\d{1,2})(?::(\d{2}))?\s*മണിക്ക്""")
        val multiMatches = multiTimeRegex.findAll(text).toList()
        val reminderIntent = listOf("ഓർമ്മിപ്പി", "ഓര്‍മിപ്പി", "remind", "റിമൈൻഡർ").any { lower.contains(it) }
        if (reminderIntent && multiMatches.size >= 2) {
            val created = mutableListOf<String>()
            multiMatches.forEachIndexed { index, match ->
                var hour = match.groupValues[2].toIntOrNull() ?: return@forEachIndexed
                val minute = match.groupValues[3].ifBlank { "0" }.toIntOrNull() ?: 0
                if (hour !in 1..12 || minute !in 0..59) return@forEachIndexed
                when (match.groupValues[1]) {
                    "രാവിലെ" -> if (hour == 12) hour = 0
                    "ഉച്ചയ്ക്ക്", "വൈകിട്ട്", "വൈകുന്നേരം", "രാത്രി" -> if (hour < 12) hour += 12
                }
                val end = if (index + 1 < multiMatches.size) multiMatches[index + 1].range.first else text.length
                val label = text.substring(match.range.last + 1, end)
                    .replace(Regex("""(ഓർമ്മിപ്പിക്കണം|ഓർമ്മിപ്പിക്കൂ|ഓര്‍മിപ്പിക്കണം|എന്നെ|എനിക്ക്|ദിവസവും|എല്ലാ ദിവസവും|ഡയറ്റ് പ്ലാൻ|പ്ലാൻ|diet plan|daily|remind me)""", RegexOption.IGNORE_CASE), "")
                    .trim(' ', ',', ';', '.', ':', '-', '!')
                    .ifBlank { "പ്ലാൻ ഓർമ്മപ്പെടുത്തൽ" }
                PersonalStore.saveReminder(context, LocalReminder(UUID.randomUUID().toString(), label, hour, minute))
                created.add("%02d:%02d %s".format(hour, minute, label))
            }
            if (created.isNotEmpty()) return "പ്ലാനിലെ " + created.size + " സമയങ്ങൾ ഫോണിൽ സേവ് ചെയ്തു. ദിവസേന ഓർമ്മപ്പെടുത്തൽ ലഭിക്കും: " + created.joinToString(" · ")
        }

        val timeMatch = Regex("""(?:(രാവിലെ|ഉച്ചയ്ക്ക്|വൈകിട്ട്|വൈകുന്നേരം|രാത്രി)\s*)?(\d{1,2})(?::(\d{2}))?\s*മണിക്ക്""").find(text)
        val daily = listOf("ദിവസവും", "എല്ലാ ദിവസവും", "ദൈനംദിനം", "daily").any { lower.contains(it) }

        if (daily && reminderIntent && timeMatch != null) {
            var hour = timeMatch.groupValues[2].toIntOrNull() ?: return null
            val minute = timeMatch.groupValues[3].ifBlank { "0" }.toIntOrNull() ?: 0
            if (hour !in 1..12 || minute !in 0..59) return "സമയം ശരിയല്ല. ഉദാഹരണം: രാവിലെ 7 മണിക്ക്."
            when (timeMatch.groupValues[1]) {
                "രാവിലെ" -> if (hour == 12) hour = 0
                "ഉച്ചയ്ക്ക്", "വൈകിട്ട്", "വൈകുന്നേരം", "രാത്രി" -> if (hour < 12) hour += 12
            }
            val title = text.replace(timeMatch.value, "")
                .replace(Regex("""(എന്നെ|എനിക്ക്|ദിവസവും|എല്ലാ ദിവസവും|ദൈനംദിനം|ഓർമ്മിപ്പിക്കണം|ഓർമ്മിപ്പിക്കൂ|ഓര്‍മിപ്പിക്കണം|remind me|daily)""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""(രാവിലെ|ഉച്ചയ്ക്ക്|വൈകിട്ട്|വൈകുന്നേരം|രാത്രി)"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim(' ', '.', ',', '!', '?')
                .ifBlank { "നിന്റെ പ്ലാൻ പൂർത്തിയാക്കുക" }
            PersonalStore.saveReminder(context, LocalReminder(UUID.randomUUID().toString(), title, hour, minute))
            return "ശരി. ദിവസവും %02d:%02d-ന് “%s” ഓർമ്മിപ്പിക്കാം. ഇത് ഫോണിൽ തന്നെ സേവ് ചെയ്തു.".format(hour, minute, title)
        }

        val taskText = when {
            text.startsWith("ടാസ്ക് ചേർക്കുക") -> text.removePrefix("ടാസ്ക് ചേർക്കുക").trim()
            text.startsWith("ടാസ്ക്") -> text.removePrefix("ടാസ്ക്").trim()
            text.startsWith("ചെയ്യേണ്ടത്") -> text.substringAfter("ചെയ്യേണ്ടത്").trimStart(' ', ':', '-')
            text.startsWith("എന്റെ പ്ലാൻ") -> text.removePrefix("എന്റെ പ്ലാൻ").trim()
            text.startsWith("പ്ലാൻ ചേർക്കുക") -> text.removePrefix("പ്ലാൻ ചേർക്കുക").trim()
            else -> ""
        }
        if (taskText.isNotBlank()) {
            val category = if (text.contains("പ്ലാൻ")) "Plan" else "Task"
            PersonalStore.saveTask(context, PersonalTask(UUID.randomUUID().toString(), taskText, category))
            return "$taskText — $category ആയി ഫോണിൽ സേവ് ചെയ്തു."
        }

        val paidTo = Regex("""^ഞാൻ\s+(.+?)\s+([\d,]+)\s*രൂപ\s+കൊടുത്തു$""").find(text)
        if (paidTo != null) {
            val person = paidTo.groupValues[1].trim()
            val amount = paidTo.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            val entry = PersonalStore.money(context).firstOrNull { it.person.equals(person, true) && it.direction == "ഞാൻ കൊടുക്കാനുള്ളത്" && it.remaining >= amount }
            if (entry != null && amount > 0) { PersonalStore.updateMoney(context, entry.copy(paidAmount=entry.paidAmount+amount)); return "$person-ന് ₹$amount തിരിച്ചടച്ചതായി രേഖപ്പെടുത്തി. ഇനി ബാക്കി ₹${entry.remaining-amount}." }
            return "$person-ന്റെ പേരിൽ ഇത്രയും ബാക്കി കടം കണ്ടെത്താനായില്ല. Personal Manager-ൽ കണക്ക് പരിശോധിക്കൂ."
        }
        val receivedFrom = Regex("""^(.+?)\s+([\d,]+)\s*രൂപ\s+തന്നു$""").find(text)
        if (receivedFrom != null) {
            val person = receivedFrom.groupValues[1].trim()
            val amount = receivedFrom.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            val entry = PersonalStore.money(context).firstOrNull { it.person.equals(person, true) && it.direction == "എനിക്ക് കിട്ടാനുള്ളത്" && it.remaining >= amount }
            if (entry != null && amount > 0) { PersonalStore.updateMoney(context, entry.copy(paidAmount=entry.paidAmount+amount)); return "$person-ൽ നിന്ന് ₹$amount ലഭിച്ചതായി രേഖപ്പെടുത്തി. ഇനി കിട്ടാനുള്ളത് ₹${entry.remaining-amount}." }
            return "$person-ന്റെ പേരിൽ ഇത്രയും കിട്ടാനുള്ള തുക കണ്ടെത്താനായില്ല. Personal Manager-ൽ കണക്ക് പരിശോധിക്കൂ."
        }
        val completedTask = Regex("""^(?:ടാസ്ക്|ചെയ്യേണ്ടത്)\s+(.+?)\s+(?:പൂർത്തിയായി|കഴിഞ്ഞു)$""").find(text)
        if (completedTask != null) {
            val title = completedTask.groupValues[1].trim()
            val task = PersonalStore.tasks(context).firstOrNull { it.title.equals(title, true) && !it.done }
            if (task != null) { PersonalStore.saveTask(context, task.copy(done=true)); return "ശരി. $title പൂർത്തിയായതായി സേവ് ചെയ്തു." }
            return "ആ ടാസ്ക് കണ്ടെത്താനായില്ല. Tasks / Plans വിഭാഗത്തിൽ പരിശോധിക്കൂ."
        }
        val styleQuestion = listOf("ഡ്രസ് സ്റ്റൈൽ", "എനിക്ക് ചേരുന്ന ഡ്രസ്", "എന്ത് ഡ്രസ്", "ഹെയർകട്ട്", "മുടി വെട്ട്", "ഹെയർ സ്റ്റൈൽ", "ഗ്രൂമിങ്", "grooming", "haircut", "outfit").any { lower.contains(it) }
        if (styleQuestion) {
            val profile = PersonalStore.style(context)
            val face = profile.faceShape.ifBlank { "മുഖത്തിന്റെ ആകൃതി ഇനിയും നൽകിയിട്ടില്ല" }
            val hair = profile.hairType.ifBlank { "മുടിയുടെ സ്വഭാവം ഇനിയും നൽകിയിട്ടില്ല" }
            val clothes = profile.clothingStyle.ifBlank { "ഇഷ്ടമുള്ള വസ്ത്രശൈലി ഇനിയും നൽകിയിട്ടില്ല" }
            return "നിന്റെ Style Profile: മുഖം - $face; മുടി - $hair; വസ്ത്രശൈലി - $clothes. പൊതുവായ നിർദേശം: ദിവസേന ഉപയോഗത്തിന് നന്നായി ഫിറ്റ് ചെയ്യുന്ന solid-colour T-shirt/shirt, dark jeans അല്ലെങ്കിൽ chinos, വൃത്തിയുള്ള sneakers തിരഞ്ഞെടുക്കാം. ഹെയർകട്ടിന് മുഖത്തിന്റെ ആകൃതിയും മുടിയുടെ സ്വഭാവവും അറിയണം. Personal Manager-ലെ Style വിഭാഗത്തിൽ വിവരങ്ങൾ ചേർത്താൽ കൂടുതൽ കൃത്യമായ നിർദേശം നൽകാം."
        }
        val savingsQuestion = listOf("സേവിങ്സ്", "സേവിംഗ്സ്", "ബാക്കി പണം", "എത്ര രൂപ ബാക്കി").any { lower.contains(it) }
        if (savingsQuestion) {
            val entries = PersonalStore.money(context)
            val income = entries.filter { it.direction == "വരുമാനം" }.sumOf { it.amount }
            val expenses = entries.filter { it.direction == "ചെലവ്" }.sumOf { it.amount }
            val receivableTotal = entries.filter { it.direction == "എനിക്ക് കിട്ടാനുള്ളത്" }.sumOf { it.amount }
            val payableTotal = entries.filter { it.direction == "ഞാൻ കൊടുക്കാനുള്ളത്" }.sumOf { it.amount }
            return "നീ രേഖപ്പെടുത്തിയ കണക്കുപ്രകാരം: വരുമാനം ₹$income, ചെലവ് ₹$expenses, ബാക്കി ₹${income-expenses}. നിനക്ക് കിട്ടാനുള്ള കടം ₹$receivableTotal; കൊടുക്കാനുള്ളത് ₹$payableTotal. എല്ലാ വരുമാനവും ചെലവും ചേർത്താൽ മാത്രമേ കണക്ക് കൃത്യമാകൂ."
        }

        val incomeMatch = Regex("""^(?:എനിക്ക്|എന്റെ വരുമാനം)\s*([\d,]+)\s*രൂപ\s*(?:വരുമാനം|കിട്ടി|ലഭിച്ചു)?$""").find(text)
            ?: Regex("""^([\d,]+)\s*രൂപ\s*(?:വരുമാനം|കിട്ടി|ലഭിച്ചു)$""").find(text)
        if (incomeMatch != null) {
            val amount = incomeMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            if (amount > 0) {
                PersonalStore.saveMoney(context, MoneyEntry(UUID.randomUUID().toString(), "വരുമാനം", amount, "വരുമാനം", ""))
                return "₹$amount വരുമാനമായി സേവ് ചെയ്തു. സേവിങ്സ് കണക്ക് അപ്‌ഡേറ്റ് ചെയ്തു."
            }
        }

        val expenseMatch = Regex("""^(?:ഞാൻ\s*)?([\d,]+)\s*രൂപ\s*(?:ചെലവാക്കി|ചെലവായി|ചെലവിട്ടു)$""").find(text)
        if (expenseMatch != null) {
            val amount = expenseMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            if (amount > 0) {
                PersonalStore.saveMoney(context, MoneyEntry(UUID.randomUUID().toString(), "ചെലവ്", amount, "ചെലവ്", ""))
                return "₹$amount ചെലവായി സേവ് ചെയ്തു. സേവിങ്സ് കണക്ക് അപ്‌ഡേറ്റ് ചെയ്തു."
            }
        }
        val receivable = Regex("""^(.+?)\s+എനിക്ക്\s+([\d,]+)\s*രൂപ\s+തരാനുണ്ട്$""").find(text)
        if (receivable != null) {
            val person = receivable.groupValues[1].trim()
            val amount = receivable.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            if (person.isNotBlank() && amount > 0) {
                PersonalStore.saveMoney(context, MoneyEntry(UUID.randomUUID().toString(), person, amount, "എനിക്ക് കിട്ടാനുള്ളത്", ""))
                return "$person-ൽ നിന്ന് ₹$amount നിനക്ക് കിട്ടാനുണ്ട്. ഫോണിൽ സേവ് ചെയ്തു."
            }
        }

        val payable = Regex("""^ഞാൻ\s+(.+?)\s+([\d,]+)\s*രൂപ\s+കൊടുക്കാനുണ്ട്$""").find(text)
        if (payable != null) {
            val person = payable.groupValues[1].trim()
            val amount = payable.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            if (person.isNotBlank() && amount > 0) {
                PersonalStore.saveMoney(context, MoneyEntry(UUID.randomUUID().toString(), person, amount, "ഞാൻ കൊടുക്കാനുള്ളത്", ""))
                return "$person-ന് ₹$amount കൊടുക്കാനുണ്ട്. ഫോണിൽ സേവ് ചെയ്തു."
            }
        }
        return null
    }
}
