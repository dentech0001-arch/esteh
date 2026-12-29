package id.esteh.buku

import org.json.JSONArray
import org.json.JSONObject
import java.time.YearMonth

private fun field(text: String): String {
    val safe = if (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$text" else text
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun Book.csv(period: YearMonth): String = buildString {
    append("\uFEFFTanggal,Jenis,Produk atau kategori,Jumlah,Harga satuan,Modal satuan,Pemasukan,Pengeluaran,Catatan\r\n")
    for (row in month(period).asReversed()) {
        val expense = row.type == EXPENSE
        append(listOf(row.day, field(row.type), field(row.label), row.qty, row.price, row.cost,
            if (expense) 0 else row.amount(), if (expense) row.amount() else 0,
            field(row.note)).joinToString(","))
        append("\r\n")
    }
}

fun Book.backup(): String {
    val catalog = JSONArray()
    products.forEach { p ->
        catalog.put(JSONObject().put("id", p.id).put("name", p.name).put("price", p.price)
            .put("cost", p.cost).put("stock", p.stock).put("active", p.active))
    }
    val rows = JSONArray()
    entries.forEach { e ->
        rows.put(JSONObject().put("id", e.id).put("day", e.day).put("type", e.type)
            .put("label", e.label).put("price", e.price).put("qty", e.qty)
            .put("productId", e.productId).put("cost", e.cost).put("note", e.note))
    }
    return JSONObject().put("esteh", 1).put("products", catalog).put("entries", rows).toString()
}

private fun <T> JSONArray.read(convert: (JSONObject) -> T) = List(length()) { convert(getJSONObject(it)) }

fun parseBackup(text: String): Book {
    val root = JSONObject(text)
    require(root.getInt("esteh") == 1) { "Format cadangan tidak sesuai" }
    return Book(
        root.getJSONArray("products").read {
            Product(it.getLong("id"), it.getString("name"), it.getLong("price"),
                it.getLong("cost"), it.getInt("stock"), it.getBoolean("active"))
        },
        root.getJSONArray("entries").read {
            Entry(it.getLong("id"), it.getString("day"), it.getString("type"), it.getString("label"),
                it.getLong("price"), it.getInt("qty"), it.getLong("productId"),
                it.getLong("cost"), it.getString("note"))
        }
    )
}
