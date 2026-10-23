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

import erp_marketing.backend.configuracao.entity.PosicaoLogo;

/**
 * RF11, RN20: o logo nunca é desenhado pela IA externa. O sistema pega o logo original da empresa e o desenha
 * por cima da imagem devolvida pela IA, no canto configurado, com Java2D. O resultado é sempre PNG.
 * <p>
 * O tamanho do logo é relativo ao lado menor da imagem, para ficar igual no feed (1:1) e no stories (9:16).
 */
@Component
public class SobrepositorLogo {

	/** Tamanho padrão: o logo cabe num quadrado de 20% do lado menor da imagem. */
	static final double TAMANHO_RELATIVO = 0.20;
	/** Distância do logo até as bordas: 4% do lado menor. */
	static final double MARGEM_RELATIVA = 0.04;

	/**
	 * @param logo nulo = empresa sem logo cadastrado: a imagem volta igual (só convertida para PNG)
	 */
	public byte[] aplicar(byte[] imagem, byte[] logo, PosicaoLogo posicao) {
		return aplicar(imagem, logo, posicao, TAMANHO_RELATIVO);
	}

	/**
	 * @param tamanhoRelativo lado do quadrado em que o logo cabe, em fração do lado menor da imagem (0,20 = 20%)
	 */
	public byte[] aplicar(byte[] imagem, byte[] logo, PosicaoLogo posicao, double tamanhoRelativo) {
		BufferedImage base = ler(imagem);
		// ARGB: a imagem final aceita a transparência do logo nas bordas
		BufferedImage resultado = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = resultado.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.drawImage(base, 0, 0, null);
			if (logo != null) {
				desenharLogo(g, ler(logo), base.getWidth(), base.getHeight(), posicao, tamanhoRelativo);
			}
		} finally {
			g.dispose();
		}
		return png(resultado);
	}

	private static void desenharLogo(Graphics2D g, BufferedImage logo, int largura, int altura, PosicaoLogo posicao,
			double tamanhoRelativo) {
		int ladoMenor = Math.min(largura, altura);
		double limite = ladoMenor * tamanhoRelativo;
		// Mantém a proporção do logo: com 20%, um logo largo fica com 20% de largura e um alto com 20% de altura
		double escala = Math.min(limite / logo.getWidth(), limite / logo.getHeight());
		int w = Math.max(1, (int) Math.round(logo.getWidth() * escala));
		int h = Math.max(1, (int) Math.round(logo.getHeight() * escala));
		int margem = (int) Math.round(ladoMenor * MARGEM_RELATIVA);

		int x = switch (posicao) {
			case SUP_ESQ, INF_ESQ -> margem;
			case SUP_DIR, INF_DIR -> largura - w - margem;
		};
		int y = switch (posicao) {
			case SUP_ESQ, SUP_DIR -> margem;
			case INF_ESQ, INF_DIR -> altura - h - margem;
		};
		g.drawImage(logo, x, y, w, h, null);
	}

	private static BufferedImage ler(byte[] bytes) {
		try {
			BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(bytes));
			if (imagem == null) {
				throw new IllegalArgumentException("Formato de imagem não reconhecido.");
			}
			return imagem;
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler a imagem.", e);
		}
	}

	private static byte[] png(BufferedImage imagem) {
		try {
			ByteArrayOutputStream saida = new ByteArrayOutputStream();
			ImageIO.write(imagem, "png", saida);
			return saida.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível gravar a imagem.", e);
		}
	}

}
