package com.aplicacionventas.app.data.exportacion

import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class HojaXlsx(val nombre: String, val columnas: List<String>, val filas: Sequence<List<String>>)

/**
 * Exportador SpreadsheetML limitado a tablas de texto, sin fórmulas, macros ni vínculos.
 * Escribe ZIP/XML en flujo usando APIs disponibles en Android; no carga un motor de Excel.
 */
object EscritorXlsx {
    private const val NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private val escapeExcel = Regex("_[xX][0-9a-fA-F]{4}_")

    fun escribir(salida: OutputStream, hojas: List<HojaXlsx>, comprobarCancelacion: () -> Unit = {}) {
        require(hojas.isNotEmpty() && hojas.map { it.nombre }.distinct().size == hojas.size)
        hojas.forEach {
            require(it.nombre.matches(Regex("[A-Za-z][A-Za-z0-9 ]{0,30}"))) { "Nombre de hoja inválido." }
            require(it.columnas.isNotEmpty() && it.columnas.size <= 16384)
        }
        ZipOutputStream(salida).use { zip ->
            fun entrada(nombre: String, contenido: (java.io.Writer) -> Unit) {
                comprobarCancelacion()
                zip.putNextEntry(ZipEntry(nombre))
                val writer = OutputStreamWriter(zip, Charsets.UTF_8).buffered()
                writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                contenido(writer)
                writer.flush()
                zip.closeEntry()
            }
            entrada("[Content_Types].xml") { w ->
                w.write("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
                w.write("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
                w.write("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
                w.write("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
                w.write("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
                hojas.indices.forEach { i ->
                    w.write("<Override PartName=\"/xl/worksheets/sheet${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
                }
                w.write("</Types>")
            }
            entrada("_rels/.rels") {
                it.write("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$REL/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            }
            entrada("xl/workbook.xml") { w ->
                w.write("<workbook xmlns=\"$NS\" xmlns:r=\"$REL\"><sheets>")
                hojas.forEachIndexed { i, h ->
                    w.write("<sheet name=\"${h.nombre}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>")
                }
                w.write("</sheets></workbook>")
            }
            entrada("xl/_rels/workbook.xml.rels") { w ->
                w.write("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
                hojas.indices.forEach { i ->
                    w.write("<Relationship Id=\"rId${i + 1}\" Type=\"$REL/worksheet\" Target=\"worksheets/sheet${i + 1}.xml\"/>")
                }
                w.write("<Relationship Id=\"estilos\" Type=\"$REL/styles\" Target=\"styles.xml\"/></Relationships>")
            }
            entrada("xl/styles.xml") {
                it.write("<styleSheet xmlns=\"$NS\"><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
                    "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                    "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
                    "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                    "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                    "<cellXfs count=\"2\"><xf numFmtId=\"49\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                    "<xf numFmtId=\"49\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyNumberFormat=\"1\"/></cellXfs>" +
                    "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>")
            }
            hojas.forEachIndexed { indice, hoja ->
                entrada("xl/worksheets/sheet${indice + 1}.xml") { w ->
                    w.write("<worksheet xmlns=\"$NS\"><sheetViews><sheetView workbookViewId=\"0\">" +
                        "<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>" +
                        "</sheetView></sheetViews><cols><col min=\"1\" max=\"${hoja.columnas.size}\" width=\"24\" customWidth=\"1\"/></cols><sheetData>")
                    fun fila(numero: Int, valores: List<String>) {
                        comprobarCancelacion()
                        require(numero <= 1048576 && valores.size == hoja.columnas.size) { "La hoja excede los límites de Excel." }
                        w.write("<row r=\"$numero\">")
                        valores.forEachIndexed { columna, valor ->
                            require(valor.length <= 32767) { "Texto demasiado largo en ${hoja.nombre}, fila $numero." }
                            w.write("<c r=\"${columnaExcel(columna)}$numero\" s=\"${if (numero == 1) 1 else 0}\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                            w.write(textoXml(valor))
                            w.write("</t></is></c>")
                        }
                        w.write("</row>")
                    }
                    fila(1, hoja.columnas)
                    var numero = 1
                    hoja.filas.forEach { fila(++numero, it) }
                    w.write("</sheetData><autoFilter ref=\"A1:${columnaExcel(hoja.columnas.lastIndex)}$numero\"/></worksheet>")
                }
            }
        }
    }

    private fun columnaExcel(indice: Int): String {
        var n = indice + 1
        val nombre = StringBuilder()
        while (n > 0) { nombre.append(('A'.code + (n - 1) % 26).toChar()); n = (n - 1) / 26 }
        return nombre.reverse().toString()
    }

    private fun textoXml(texto: String): String {
        // Protege secuencias literales como _x0041_ para que Excel no las convierta en otra letra.
        val protegido = escapeExcel.replace(texto) { "_x005F_" + it.value.substring(1) }
        val resultado = StringBuilder()
        var i = 0
        while (i < protegido.length) {
            val c = protegido[i]
            when {
                c.isHighSurrogate() -> {
                    require(i + 1 < protegido.length && protegido[i + 1].isLowSurrogate()) { "Texto Unicode inválido." }
                    resultado.append(c).append(protegido[++i])
                }
                c.isLowSurrogate() || c == '\uFFFE' || c == '\uFFFF' ||
                    (c.code < 32 && c != '\t' && c != '\n' && c != '\r') ->
                    throw IllegalArgumentException("Un texto contiene caracteres que no se pueden exportar a XML.")
                c == '&' -> resultado.append("&amp;")
                c == '<' -> resultado.append("&lt;")
                c == '>' -> resultado.append("&gt;")
                c == '\r' -> resultado.append("&#13;")
                else -> resultado.append(c)
            }
            i++
        }
        return resultado.toString()
    }
}
