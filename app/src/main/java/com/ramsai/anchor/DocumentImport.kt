package com.ramsai.anchor

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

// Extraction runs on the device. Nothing is uploaded.
object DocumentImport {

    private var loaderReady = false

    fun init(context: Context) {
        if (!loaderReady) {
            PDFBoxResourceLoader.init(context.applicationContext)
            loaderReady = true
        }
    }

    fun sample(context: Context): String =
        context.assets.open("saas-agreement.txt").bufferedReader().use { it.readText() }

    fun read(context: Context, uri: Uri): Result<String> = runCatching {
        init(context)
        val type = context.contentResolver.getType(uri).orEmpty()
        val name = uri.lastPathSegment.orEmpty()

        context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "Could not open that file" }
            if (type.contains("pdf") || name.endsWith(".pdf", ignoreCase = true)) {
                PDDocument.load(stream).use { doc ->
                    // Two-column layouts come out scrambled without this.
                    val stripper = PDFTextStripper().apply { sortByPosition = true }
                    stripper.getText(doc)
                }
            } else {
                stream.bufferedReader().readText()
            }
        }
    }.mapCatching { text ->
        require(text.trim().length >= 200) {
            "That file has almost no readable text. A scanned contract needs to be a text PDF, not a photo."
        }
        text
    }
}
