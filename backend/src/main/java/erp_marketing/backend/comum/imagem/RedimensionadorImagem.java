package erp_marketing.backend.comum.imagem;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

/**
 * Reduz imagens com Java2D, mantendo a proporção. Usado nas miniaturas das listagens e,
 * na etapa 8, para redimensionar a foto do produto antes do envio à IA externa (RNF08).
 */
@Component
public class RedimensionadorImagem {

	/**
	 * Devolve a imagem em PNG cabendo num quadrado de "ladoMaximo" pixels.
	 * Imagens já menores que isso não são ampliadas. Lê JPEG, PNG e WebP (plugin TwelveMonkeys).
	 */
	public byte[] reduzirParaPng(byte[] original, int ladoMaximo) {
		try {
			BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(original));
			if (imagem == null) {
				throw new IllegalArgumentException("Formato de imagem não reconhecido.");
			}
			double escala = Math.min(1.0,
					(double) ladoMaximo / Math.max(imagem.getWidth(), imagem.getHeight()));
			int largura = Math.max(1, (int) Math.round(imagem.getWidth() * escala));
			int altura = Math.max(1, (int) Math.round(imagem.getHeight() * escala));

			// ARGB preserva a transparência de PNG e WebP
			BufferedImage reduzida = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = reduzida.createGraphics();
			try {
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
				g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g.drawImage(imagem, 0, 0, largura, altura, null);
			} finally {
				g.dispose();
			}

			ByteArrayOutputStream saida = new ByteArrayOutputStream();
			ImageIO.write(reduzida, "png", saida);
			return saida.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível redimensionar a imagem.", e);
		}
	}

}
