package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class MarcaDaguaTest {
    private static byte[] png(int w, int h, Color cor) throws Exception {
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(cor);
        g.fillRect(0, 0, w, h);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static boolean mudouNaRegiao(BufferedImage img, int x0, int y0, int x1, int y1, Color fundo) {
        for (int x = x0; x < x1; x++)
            for (int y = y0; y < y1; y++) {
                var c = new Color(img.getRGB(x, y));
                if (Math.abs(c.getRed() - fundo.getRed()) + Math.abs(c.getGreen() - fundo.getGreen()) + Math.abs(c.getBlue() - fundo.getBlue()) > 60) return true;
            }
        return false;
    }

    @Test
    void marcaFicaNoCantoInferiorDireitoEOTamanhoNaoMuda() throws Exception {
        var fundo = new Color(40, 90, 70);
        var original = png(800, 600, fundo);
        var marcada = ImageIO.read(new ByteArrayInputStream(MarcaDagua.aplicar(original)));
        assertEquals(800, marcada.getWidth());
        assertEquals(600, marcada.getHeight());
        assertTrue(mudouNaRegiao(marcada, 500, 540, 800, 600, fundo), "o texto aparece no canto inferior direito");
        assertFalse(mudouNaRegiao(marcada, 0, 0, 400, 300, fundo), "o resto da foto fica igual");
    }

    @Test
    void entregaJpgENaoAceitaArquivoQueNaoEhImagem() throws Exception {
        var saida = MarcaDagua.aplicar(png(200, 120, Color.WHITE));
        assertEquals((byte) 0xFF, saida[0]);
        assertEquals((byte) 0xD8, saida[1]);
        assertThrows(java.io.IOException.class, () -> MarcaDagua.aplicar("nao sou imagem".getBytes()));
    }

    @Test
    void jpgLevaAvisoDeDireitosEOCodigoDaFotoEscondidos() throws Exception {
        var saida = MarcaDagua.aplicar(png(300, 200, Color.GRAY), "abc-123\"<x>");
        var texto = new String(saida, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(texto.contains(MarcaDagua.AVISO), "aviso de direitos no marcador COM");
        assertTrue(texto.contains("Foto abc-123x"), "código da foto, só com caracteres seguros");
        assertNotNull(ImageIO.read(new ByteArrayInputStream(saida)), "continua sendo um JPG válido");
    }

    @Test
    void leWebp() {
        // O plugin TwelveMonkeys registra o leitor de WEBP (o formato que o sistema grava ao reduzir as fotos).
        assertTrue(ImageIO.getImageReadersByFormatName("webp").hasNext());
    }
}
