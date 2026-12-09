package za.co.hbit.codedeck.scan

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import za.co.hbit.codedeck.parse.CodeFormat
import java.io.File

/** Keeps the running batch on disk, so it is still there if Android closes the app. */
class BatchStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "batch.json"))

    data class Saved(val batchMode: Boolean, val rows: List<BatchRow>)

    fun load(): Saved? = runCatching {
        val json = JSONObject(file.readFully().toString(Charsets.UTF_8))
        val rows = json.getJSONArray("rows")
        Saved(
            batchMode = json.getBoolean("batch"),
            rows = List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                BatchRow(
                    id = row.getLong("id"),
                    format = CodeFormat.fromName(row.getString("format")),
                    value = row.getString("value"),
                    count = row.getInt("count"),
                    time = row.getLong("time"),
                )
            },
        )
    }.getOrNull()

    @Synchronized
    fun save(saved: Saved) {
        val rows = JSONArray()
        for (row in saved.rows) {
            rows.put(
                JSONObject().put("id", row.id).put("format", row.format.name).put("value", row.value)
                    .put("count", row.count).put("time", row.time),
            )
        }
        val bytes = JSONObject().put("batch", saved.batchMode).put("rows", rows).toString().toByteArray(Charsets.UTF_8)
        val stream = runCatching { file.startWrite() }.getOrNull() ?: return
        runCatching {
            stream.write(bytes)
            file.finishWrite(stream)
        }.onFailure { file.failWrite(stream) }
    }
}
