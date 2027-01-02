package id.esteh.buku

import org.json.JSONArray
import org.json.JSONObject
import java.time.YearMonth

private fun field(text: String): String {
    val safe = if (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$text" else text
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun Book.csv(period: YearMonth): String = buildString {
    append("\uFEFFTanggal,Jenis,Produk atau kategori,Jumlah,Harga satuan,Modal satuan,Pemasukan,Pengeluaran,Catatan,Kategori produk,Status,Nomor pesanan,Waktu pencatatan,Waktu pembatalan,Alasan pembatalan\r\n")
    for (row in month(period).asReversed()) {
        val expense = row.type == EXPENSE
        val void = row.cancelled()
        append(listOf(row.day, field(row.type), field(row.label), if (void) 0 else row.qty, row.price, row.cost,
            if (expense || void) 0 else row.amount(), if (expense && !void) row.amount() else 0,
            field(row.note), field(row.category), if (void) "Dibatalkan" else "Aktif",
            field(row.ticket), field(row.recordedAt), field(row.cancelledAt), field(row.reason)).joinToString(","))
        append("\r\n")
    }
}

fun Book.backup(): String {
    val groups = JSONArray()
    categories.forEach { c ->
        groups.put(JSONObject().put("id", c.id).put("name", c.name).put("style", c.style))
    }
    val catalog = JSONArray()
    products.forEach { p ->
        catalog.put(JSONObject().put("id", p.id).put("name", p.name).put("price", p.price)
            .put("cost", p.cost).put("stock", p.stock).put("active", p.active).put("categoryId", p.categoryId)
            .put("photo", p.photo).put("archived", p.archived))
    }
    val rows = JSONArray()
    entries.forEach { e ->
        rows.put(JSONObject().put("id", e.id).put("day", e.day).put("type", e.type)
            .put("label", e.label).put("price", e.price).put("qty", e.qty)
            .put("productId", e.productId).put("cost", e.cost).put("note", e.note)
            .put("category", e.category).put("ticket", e.ticket).put("recordedAt", e.recordedAt)
            .put("cancelledAt", e.cancelledAt).put("reason", e.reason))
    }
    return JSONObject().put("esteh", 3).put("products", catalog).put("entries", rows)
        .put("categories", groups).toString()
}

private fun <T> JSONArray.read(convert: (JSONObject) -> T) = List(length()) { convert(getJSONObject(it)) }

fun parseBackup(text: String): Book {
    val root = JSONObject(text)
    val version = root.getInt("esteh")
    require(version in 1..3) { "Format cadangan tidak sesuai" }
    return Book(
        root.getJSONArray("products").read {
            Product(it.getLong("id"), it.getString("name"), it.getLong("price"),
                it.getLong("cost"), it.getInt("stock"), it.getBoolean("active"),
                if (version == 1) OTHER else it.getLong("categoryId"),
                if (version >= 3) it.getString("photo") else "",
                version >= 3 && it.getBoolean("archived"))
        },
        root.getJSONArray("entries").read {
            val type = it.getString("type")
            val row = Entry(it.getLong("id"), it.getString("day"), type, it.getString("label"),
                it.getLong("price"), it.getInt("qty"), it.getLong("productId"),
                it.getLong("cost"), it.getString("note"))
            if (version == 1) row.copy(category = if (type == SALE) OTHER_NAME else "")
            else row.copy(category = it.getString("category"), ticket = it.getString("ticket"),
                recordedAt = it.getString("recordedAt"), cancelledAt = it.getString("cancelledAt"),
                reason = it.getString("reason"))
        },
        if (version == 1) startingCategories else root.getJSONArray("categories").read {
            DrinkCategory(it.getLong("id"), it.getString("name"), it.getInt("style"))
        }
    ).also { it.validate() }
}
