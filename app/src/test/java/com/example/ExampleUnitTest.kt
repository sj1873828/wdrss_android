package com.example

import com.example.data.model.Article
import com.example.data.model.SpritzConfig
import com.example.data.model.SpritzToken
import com.example.data.remote.WebDavService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun articleHash_isDeterministic() {
        val hash1 = Article.generateHash("Noticia 1", "https://example.com/1", "2026-10-11", "Diario")
        val hash2 = Article.generateHash("Noticia 1", "https://example.com/1", "2026-10-11", "Diario")
        assertEquals(hash1, hash2)
        assertNotNull(hash1)
    }

    @Test
    fun spritzToken_calculatesPivotCorrectly() {
        val config = SpritzConfig()
        val tokenShort = SpritzToken.fromWord("hola", config)
        assertEquals(1, tokenShort.pivot)

        val tokenMedium = SpritzToken.fromWord("noticias", config)
        assertEquals(2, tokenMedium.pivot)
    }

    @Test
    fun cleanCategoryTitle_removesEncodingAndSuffixes() {
        assertEquals("Noticias Locales", WebDavService.cleanCategoryTitle("noticias%20locales_sync.txt"))
        assertEquals("Tecnología", WebDavService.cleanCategoryTitle("tecnolog%C3%ADa_sync.txt"))
        assertEquals("Ciencia Y Salud", WebDavService.cleanCategoryTitle("ciencia-y-salud.txt"))
        assertEquals("Titulares", WebDavService.cleanCategoryTitle("titulares_sync.txt"))
    }

    @Test
    fun readabilityExtractor_extractsCompleteArticleFromHtml() {
        val sampleHtml = """
            <!DOCTYPE html>
            <html>
            <head>
                <title>Noticia de Prueba</title>
                <meta property="og:title" content="El Gran Avance Tecnológico en 2026" />
                <meta property="og:image" content="https://example.com/hero.jpg" />
            </head>
            <body>
                <header class="site-header"><nav>Menu Principal</nav></header>
                <article class="article article-normal">
                    <header class="article-header">
                        <h1>El Gran Avance Tecnológico en 2026</h1>
                        <div class="post-entradilla">
                            <p>Este es el párrafo principal o entradilla que resume la noticia completamente.</p>
                        </div>
                    </header>
                    <div class="article-content">
                        <p>En el primer bloque se detallan los antecedentes del desarrollo histórico.</p>
                        <p>El segundo bloque profundiza en los resultados obtenidos tras meses de investigación.</p>
                        <h2>Detalles Técnicos</h2>
                        <p>Los ingenieros lograron reducir el consumo energético a la mitad.</p>
                        <p>Finalmente, se espera que el producto llegue al mercado el próximo trimestre.</p>
                    </div>
                </article>
                <footer class="site-footer">Pie de página y avisos legales</footer>
            </body>
            </html>
        """.trimIndent()

        val result = com.example.util.ReadabilityExtractor.extract(sampleHtml, "https://example.com/articulo")
        assertEquals("El Gran Avance Tecnológico en 2026", result.title)
        assertEquals("https://example.com/hero.jpg", result.imageUrl)
        org.junit.Assert.assertTrue(result.text.contains("entradilla que resume"))
        org.junit.Assert.assertTrue(result.text.contains("antecedentes del desarrollo"))
        org.junit.Assert.assertTrue(result.text.contains("reducir el consumo energético"))
        org.junit.Assert.assertTrue(result.text.contains("llegue al mercado el próximo trimestre"))
        org.junit.Assert.assertFalse(result.text.contains("Menu Principal"))
        org.junit.Assert.assertFalse(result.text.contains("Pie de página"))
    }

    @Test
    fun extractGroupLanguage_detectsJsonAndSyncTxtLanguages() {
        assertEquals("en", WebDavService.extractGroupLanguage("tech_en.json", "tech en"))
        assertEquals("en", WebDavService.extractGroupLanguage("_en.json", "en"))
        assertEquals("en", WebDavService.extractGroupLanguage("_en_sync.txt", "en"))
        assertEquals("fr", WebDavService.extractGroupLanguage("noticias_fr_archivo.json", "noticias fr"))
        assertEquals(null, WebDavService.extractGroupLanguage("titulares.json", "titulares"))
        assertEquals(null, WebDavService.extractGroupLanguage("noticias_archivo.json", "noticias"))
    }

    @Test
    fun jsonAndArchiveNaming_extractsIdsTitlesAndRemoteBaseNames() {
        assertEquals("Noticias Locales", WebDavService.cleanCategoryTitle("noticias%20locales.json"))
        assertEquals("Tecnología", WebDavService.cleanCategoryTitle("tecnolog%C3%ADa_archivo.json"))
        assertEquals("noticias locales", WebDavService.normalizeGroupId("noticias%20locales.json"))
        assertEquals("ciencia y salud", WebDavService.normalizeGroupId("ciencia-y-salud_archivo.json"))
        assertEquals("tech_en", WebDavService.extractRemoteBaseName("tech_en.json"))
        assertEquals("noticias locales", WebDavService.extractRemoteBaseName("noticias%20locales_archivo.json"))
    }

    @Test
    fun analyzeKeywords_normalizesAccentsAndFiltersStopwords() {
        assertEquals("tecnologia", WebDavService.normalizeKeywordText("Tecnología"))
        assertEquals("espana", WebDavService.normalizeKeywordText("España"))

        val keywords = WebDavService.analyzeKeywords(
            "Inteligencia Artificial en España revoluciona la medicina y la inteligencia aplicada"
        )
        assertEquals(3, keywords.size)
        val norms = keywords.map { it.norm }
        org.junit.Assert.assertTrue(norms.contains("inteligencia"))
        org.junit.Assert.assertFalse(norms.contains("en"))
        org.junit.Assert.assertFalse(norms.contains("la"))
    }

    @Test
    fun generateRssXml_producesValidRss20FeedWithCdataAndEnclosure() {
        val service = WebDavService()
        val article = Article(
            hash = "h1",
            groupName = "tech",
            title = "Lanzamiento <Nuevo>",
            description = "Resumen & detalles del sistema",
            link = "https://example.com/post?a=1&b=2",
            pubDate = "Wed, 16 Dec 2026 10:00:00 GMT",
            timestamp = 1797415200000L,
            image = "https://example.com/cover.webp",
            sourceTitle = "Tech Daily"
        )
        val xml = service.generateRssXml(listOf(article), "Tecnología", "https://example.com/")
        org.junit.Assert.assertTrue(xml.contains("<rss version=\"2.0\">"))
        org.junit.Assert.assertTrue(xml.contains("<title><![CDATA[Lanzamiento <Nuevo>]]></title>"))
        org.junit.Assert.assertTrue(xml.contains("<description><![CDATA[Resumen & detalles del sistema]]></description>"))
        org.junit.Assert.assertTrue(xml.contains("type=\"image/webp\""))
        org.junit.Assert.assertTrue(xml.contains("<link>https://example.com/post?a=1&amp;b=2</link>"))
    }

    @Test
    fun localStorageSignatures_detectsChangesInFilesAndFolders() {
        val sigA = com.example.data.local.LocalStorageSignatures.computeFileSignature(1024L, 1700000L, "Track.mp3")
        val sigSame = com.example.data.local.LocalStorageSignatures.computeFileSignature(1024L, 1700000L, "track.mp3")
        val sigModifiedDate = com.example.data.local.LocalStorageSignatures.computeFileSignature(1024L, 1700005L, "Track.mp3")
        val sigModifiedSize = com.example.data.local.LocalStorageSignatures.computeFileSignature(2048L, 1700000L, "Track.mp3")

        assertEquals(sigA, sigSame)
        org.junit.Assert.assertNotEquals(sigA, sigModifiedDate)
        org.junit.Assert.assertNotEquals(sigA, sigModifiedSize)

        val folderSig1 = com.example.data.local.LocalStorageSignatures.computeFolderSignature(
            folderLastModifiedMs = 5000L,
            childEntries = listOf("a.mp3" to sigA, "b.flac" to sigModifiedSize)
        )
        val folderSigReordered = com.example.data.local.LocalStorageSignatures.computeFolderSignature(
            folderLastModifiedMs = 5000L,
            childEntries = listOf("b.flac" to sigModifiedSize, "a.mp3" to sigA)
        )
        val folderSigChanged = com.example.data.local.LocalStorageSignatures.computeFolderSignature(
            folderLastModifiedMs = 5000L,
            childEntries = listOf("a.mp3" to sigModifiedDate, "b.flac" to sigModifiedSize)
        )

        assertEquals(folderSig1, folderSigReordered)
        org.junit.Assert.assertNotEquals(folderSig1, folderSigChanged)
        org.junit.Assert.assertTrue(com.example.data.local.LocalStorageSignatures.isAudioExtension("song.FLAC"))
        org.junit.Assert.assertFalse(com.example.data.local.LocalStorageSignatures.isAudioExtension("notes.pdf"))
        org.junit.Assert.assertTrue(com.example.data.local.LocalStorageSignatures.isFolderArtFile("Cover.JPG"))
    }
}
