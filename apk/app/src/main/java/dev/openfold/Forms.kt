package dev.openfold

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.*

@Composable
internal fun FormCard(vm: Workspace, form: Form, enabled: Boolean) {
    var encoded by rememberSaveable(form.id) { mutableStateOf(body().toString()) }
    var invalid by rememberSaveable(form.id) { mutableStateOf(false) }
    val answers = remember(encoded) { json.parseToJsonElement(encoded).jsonObject }
    val defaults = remember(form) { form.fields.mapNotNull { field -> field.default?.let { field.key to it } }.toMap() }
    val values = defaults + answers
    val visible = form.fields.filter { field ->
        !field.hidden && field.whenVisible.all { condition ->
            val same = values[condition.key] == condition.value
            if (condition.op == "neq") !same else same
        }
    }
    GlassSurface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Heading(form.title.ifBlank { stringResource(R.string.question) })
            visible.forEach { field ->
                key(field.key) {
                    FormInput(field, values[field.key]) { value ->
                        encoded = JsonObject(answers + (field.key to value)).toString()
                        invalid = false
                    }
                }
            }
            if (invalid) Text(stringResource(R.string.form_invalid), color = MaterialTheme.colorScheme.error)
            GlassButton(emphasized = true, onClick = {
                val result = mutableMapOf<String, JsonElement>()
                invalid = false
                for (field in visible.filter { it.type != "external" }) {
                    val raw = values[field.key]
                    val value = field.validated(raw)
                    if (value != null) result[field.key] = value
                    else if (field.required || !raw.emptyValue()) invalid = true
                }
                if (!invalid) vm.answer(form, JsonObject(result))
            }, enabled = enabled) { Text(stringResource(R.string.answer)) }
            GlassButton({ vm.dismiss(form) }, enabled = enabled) { Text(stringResource(R.string.dismiss_question)) }
        }
    }
}

internal fun JsonElement?.emptyValue() = this == null || this == JsonNull ||
    (this is JsonPrimitive && content.isBlank()) || (this is JsonArray && isEmpty())

internal fun FormField.validated(raw: JsonElement?): JsonElement? {
    if (raw.emptyValue()) return null
    val value = raw as? JsonPrimitive
    val text = value?.content.orEmpty()
    return when (type) {
        "boolean" -> value?.booleanOrNull?.let(::JsonPrimitive)
        "integer", "number" -> {
            val number = if (type == "integer") text.toLongOrNull() else text.toDoubleOrNull()?.takeIf(Double::isFinite)
            number?.takeIf { it.toDouble() >= (minimum?.doubleOrNull ?: Double.NEGATIVE_INFINITY) &&
                it.toDouble() <= (maximum?.doubleOrNull ?: Double.POSITIVE_INFINITY) }?.let(::JsonPrimitive)
        }
        "multiselect" -> (raw as? JsonArray)?.takeIf { array ->
            array.size in (minItems ?: 0)..(maxItems ?: Int.MAX_VALUE) &&
                (custom || array.all { item -> options.any { it.value == (item as? JsonPrimitive)?.content } })
        }
        "string" -> JsonPrimitive(text).takeIf {
            text.length in (minLength ?: 0)..(maxLength ?: Int.MAX_VALUE) &&
                (pattern == null || runCatching { Regex(pattern.orEmpty()).containsMatchIn(text) }.getOrDefault(false)) &&
                (options.isEmpty() || custom || options.any { it.value == text }) &&
                when (format) {
                    "email" -> android.util.Patterns.EMAIL_ADDRESS.matcher(text).matches()
                    "uri" -> runCatching { java.net.URI(text).isAbsolute }.getOrDefault(false)
                    "date" -> runCatching { java.time.LocalDate.parse(text) }.isSuccess
                    "date-time" -> runCatching { java.time.OffsetDateTime.parse(text) }.isSuccess
                    else -> true
                }
        }
        else -> null
    }
}

@Composable
internal fun FormInput(field: FormField, value: JsonElement?, change: (JsonElement) -> Unit) {
    val title = field.title ?: field.key
    val text = (value as? JsonPrimitive)?.contentOrNull.orEmpty()
    Text(title, style = MaterialTheme.typography.labelLarge)
    field.description?.let { Text(it) }
    when (field.type) {
        "external" -> {
            val handler = LocalUriHandler.current
            field.url?.let { url ->
                val uri = android.net.Uri.parse(url)
                if (uri.scheme.orEmpty() in setOf("http", "https") && !uri.host.isNullOrBlank()) {
                    GlassButton({ runCatching { handler.openUri(url) } }) { Text(stringResource(R.string.open_link)) }
                }
            }
        }
        "boolean" -> Picker(
            when (text) { "true" -> stringResource(R.string.yes); "false" -> stringResource(R.string.no); else -> title },
            listOf(true to stringResource(R.string.yes), false to stringResource(R.string.no)), { it.second }
        ) { change(JsonPrimitive(it.first)) }
        "multiselect" -> {
            val selected = (value as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet()
            for (option in field.options + selected.filter { item -> field.options.none { it.value == item } }.map { FormOption(it, it) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(option.value in selected, { checked ->
                        val next = if (checked) selected + option.value else selected - option.value
                        change(JsonArray(next.map(::JsonPrimitive)))
                    })
                    Column {
                        Text(option.label)
                        option.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            if (field.custom) {
                var custom by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(custom, { custom = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.custom)) })
                GlassButton(enabled = custom.isNotBlank(), onClick = {
                    change(JsonArray((selected + custom.trim()).map(::JsonPrimitive)))
                    custom = ""
                }) { Text(stringResource(R.string.add_choice)) }
            }
        }
        else -> {
            if (field.options.isNotEmpty()) {
                Picker(field.options.firstOrNull { it.value == text }?.label ?: title, field.options, FormOption::label) {
                    change(JsonPrimitive(it.value))
                }
            }
            if (field.options.isEmpty() || field.custom) {
                OutlinedTextField(text, { change(JsonPrimitive(it)) }, Modifier.fillMaxWidth(),
                    label = { Text(if (field.options.isNotEmpty()) stringResource(R.string.custom) else title) },
                    placeholder = field.placeholder?.let { hint -> { Text(hint) } },
                    keyboardOptions = KeyboardOptions(keyboardType = if (field.type in setOf("integer", "number")) KeyboardType.Decimal else KeyboardType.Text))
            }
        }
    }
}
