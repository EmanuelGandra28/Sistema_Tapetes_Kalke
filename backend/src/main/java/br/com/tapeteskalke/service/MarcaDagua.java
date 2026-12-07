package br.com.tapeteskalke.service;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

// Marca d'água discreta "Tapetes Kalke" no canto inferior direito das fotos públicas do catálogo.
// A foto original guardada no banco não muda: a marca é aplicada só na cópia entregue ao site.
// Lê JPG, PNG e WEBP (WEBP pelo plugin TwelveMonkeys) e devolve sempre JPG.
public final class MarcaDagua {
    public static final String TEXTO = "Tapetes Kalke";

    static {
        // Dentro do .jar do Spring Boot, garante que o leitor de WEBP (TwelveMonkeys) seja encontrado.
        ImageIO.scanForPlugins();
    }

    private MarcaDagua() {}

    public static byte[] aplicar(byte[] original) throws IOException {
        var lida = ImageIO.read(new ByteArrayInputStream(original));
        if (lida == null) throw new IOException("Formato de imagem não reconhecido");
        int w = lida.getWidth(), h = lida.getHeight();
        // JPG não tem transparência: desenha sobre fundo branco (PNG/WEBP com áreas transparentes).
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.drawImage(lida, 0, 0, null);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int tamanho = Math.max(12, Math.round(Math.min(w, h) * 0.045f));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, tamanho));
            var fm = g.getFontMetrics();
            int margem = Math.max(8, tamanho / 2);
            int x = w - fm.stringWidth(TEXTO) - margem;
            int y = h - margem - fm.getDescent();
            // Sombra escura + texto claro, ambos semitransparentes: legível em foto clara ou escura, sem tapar o tapete.
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            g.setColor(Color.BLACK);
            g.drawString(TEXTO, x + Math.max(1, tamanho / 16), y + Math.max(1, tamanho / 16));
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
            g.setColor(Color.WHITE);
            g.drawString(TEXTO, x, y);
        } finally {
            g.dispose();
        }
        return jpg(img);
    }

    private static byte[] jpg(BufferedImage img) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName("jpg").next();
        var out = new ByteArrayOutputStream();
        try (var ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            var p = writer.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(0.88f);
            writer.write(null, new IIOImage(img, null, null), p);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
