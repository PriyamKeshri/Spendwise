package com.expensetracker.statement

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds a minimal .xlsx in memory. The workbook lists [sheets] (name to worksheet XML) in tab order;
 * [fileNumbers] says which sheetN.xml part holds each, since Excel keeps the numbers when tabs move.
 */
internal fun xlsx(
    sheets: List<Pair<String, String>>,
    sharedStrings: String? = null,
    fileNumbers: List<Int> = sheets.indices.map { it + 1 },
): ByteArray {
    val parts = linkedMapOf(
        "[Content_Types].xml" to "<Types/>",
        "xl/workbook.xml" to
            """<workbook xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""" +
            sheets.indices.joinToString("") { i -> """<sheet name="${sheets[i].first}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" } +
            "</sheets></workbook>",
        "xl/_rels/workbook.xml.rels" to "<Relationships>" +
            sheets.indices.joinToString("") { i ->
                """<Relationship Id="rId${i + 1}" Type="worksheet" Target="worksheets/sheet${fileNumbers[i]}.xml"/>"""
            } +
            "</Relationships>",
    )
    sharedStrings?.let { parts["xl/sharedStrings.xml"] = it }
    sheets.forEachIndexed { i, (_, xml) -> parts["xl/worksheets/sheet${fileNumbers[i]}.xml"] = xml }

    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        parts.forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray())
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

/** Worksheet XML with each cell as an inline string; null or empty cells are left out. */
internal fun sheetXml(rows: List<List<String?>>): String = buildString {
    append("<worksheet><sheetData>")
    rows.forEachIndexed { r, cells ->
        append("""<row r="${r + 1}">""")
        cells.forEachIndexed { c, text ->
            if (!text.isNullOrEmpty()) {
                val escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                append("""<c r="${'A' + c}${r + 1}" t="inlineStr"><is><t>$escaped</t></is></c>""")
            }
        }
        append("</row>")
    }
    append("</sheetData></worksheet>")
}
