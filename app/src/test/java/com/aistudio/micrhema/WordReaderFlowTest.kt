package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WordReaderFlowTest {
    private fun render(body: String, configure: (File) -> Unit = {}): String {
        val root = Files.createTempDirectory("word-reader").toFile()
        try {
            val word = File(root, "word").apply { mkdirs() }
            File(word, "document.xml").writeText("""
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                    xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                    <w:body>$body</w:body>
                </w:document>
            """.trimIndent())
            configure(root)
            return RichDocumentParser.renderDocx(root)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun blankPrintedPagesDoNotBecomeBlankPhoneScreens() {
        val blanks = "<w:p/>" + "<w:p><w:r><w:rPr><w:b/></w:rPr><w:t>   </w:t></w:r></w:p>" +
            "<w:p><w:r><w:tab/><w:br w:type=\"page\"/><w:lastRenderedPageBreak/></w:r></w:p>"
        val result = render(blanks.repeat(16) +
            "<w:p><w:r><w:t>2. O poder da música</w:t></w:r></w:p>" +
            blanks.repeat(12) + "<w:p><w:r><w:t>Texto do estudo.</w:t></w:r></w:p>" + blanks.repeat(8))
        assertEquals("<p>2. O poder da música</p><p>Texto do estudo.</p>", result)
    }

    @Test fun repeatedManualBreaksAreBoundedAcrossFormattingRuns() {
        val repeated = "<w:r><w:rPr><w:b/></w:rPr><w:br/><w:tab/></w:r>".repeat(30)
        val result = render("<w:p>$repeated<w:r><w:t>Primeira linha</w:t></w:r>$repeated" +
            "<w:r><w:t>Segunda linha</w:t></w:r>$repeated</w:p>")
        assertEquals("<p>Primeira linha<br><br>Segunda linha</p>", result)
    }

    @Test fun preservesNormalBreaksAccentsSpacesAndFormatting() {
        val result = render("""
            <w:p><w:pPr><w:pStyle w:val="Heading2"/><w:jc w:val="center"/></w:pPr>
            <w:r><w:rPr><w:b/></w:rPr><w:t>Louvor</w:t></w:r>
            <w:r><w:t xml:space="preserve"> </w:t></w:r><w:r><w:rPr><w:i/></w:rPr><w:t>e adoração</w:t></w:r></w:p>
            <w:p><w:r><w:rPr><w:u w:val="single"/><w:b w:val="0"/></w:rPr><w:t>Fé &amp; amor</w:t></w:r>
            <w:r><w:br/><w:t>Outra linha</w:t><w:tab/><w:t>Fim</w:t></w:r></w:p>
        """)
        assertEquals("<h2 style=\"text-align:center\"><strong>Louvor</strong> <em>e adoração</em></h2>" +
            "<p><u>Fé &amp; amor</u><br>Outra linha&emsp;Fim</p>", result)
    }

    @Test fun pageBreakBetweenSentencesDoesNotJoinWords() {
        assertEquals("<p>Antes<br>Depois</p>", render("""
            <w:p><w:r><w:t>Antes</w:t><w:br w:type="page"/><w:br w:type="page"/><w:t>Depois</w:t></w:r></w:p>
        """))
    }

    @Test fun imagesTablesLinksAndContentControlsStillRender() {
        val html = render("""
            <w:p><w:r><w:drawing><a:blip r:embed="rId1"/></w:drawing></w:r></w:p>
            <w:sdt><w:sdtPr/><w:sdtContent><w:p><w:r><w:t>Texto controlado</w:t></w:r></w:p></w:sdtContent></w:sdt>
            <w:tbl><w:tr><w:tc><w:p/><w:p><w:r><w:t>Célula</w:t></w:r></w:p></w:tc><w:tc><w:p/></w:tc></w:tr></w:tbl>
            <w:p><w:hyperlink r:id="rId2"><w:r><w:t>Referência</w:t></w:r></w:hyperlink></w:p>
        """) { root ->
            File(root, "word/media").mkdirs()
            File(root, "word/media/figure.png").writeBytes(byteArrayOf(1))
            File(root, "word/_rels").mkdirs()
            File(root, "word/_rels/document.xml.rels").writeText("""
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Target="media/figure.png"/>
                    <Relationship Id="rId2" Target="https://example.org" TargetMode="External"/>
                </Relationships>
            """.trimIndent())
        }
        assertTrue(html.contains("<img src=\"word/media/figure.png\""))
        assertTrue(html.contains("<p>Texto controlado</p>"))
        assertTrue(html.contains("<td><p>Célula</p></td><td></td>"))
        assertTrue(html.contains("<a href=\"https://example.org\">Referência</a>"))
    }

    @Test fun legacyDocImportedWithEmptyLinesIsReadable() {
        assertEquals("<p>Introdução</p><p>Fé &amp; esperança</p>",
            RichDocumentParser.renderLegacyWord("\n\nIntrodução\n\n\t\n\nFé & esperança\n\n"))
    }

    @Test fun emptyAndNumberedParagraphsDoNotCreatePhantomBullets() {
        val result = render("""
            <w:p><w:pPr><w:numPr/></w:pPr><w:r><w:br/></w:r></w:p>
            <w:p><w:pPr><w:numPr/></w:pPr><w:r><w:t>Item</w:t></w:r></w:p>
        """)
        assertEquals("<p><span class=\"bullet\">•</span>Item</p>", result)
    }
}
