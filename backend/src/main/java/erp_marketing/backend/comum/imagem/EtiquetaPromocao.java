package erp_marketing.backend.comum.imagem;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

import erp_marketing.backend.configuracao.entity.PosicaoLogo;

/**
 * Etiqueta de oferta, no estilo das promoções de mercado, desenhada pelo sistema sobre a imagem da IA: selo com o
 * percentual, "OFERTA", o preço antigo riscado, o preço novo grande e o período. Como o logo (RN20), ela é
 * desenhada com Java2D e não pela IA, porque preço e datas têm de sair exatos (RN12): modelos de imagem erram
 * números com frequência.
 * <p>
 * Fica num canto de baixo, do lado oposto ao logo, com tamanho relativo ao lado menor da imagem (igual no feed
 * e no stories).
 */
@Component
public class EtiquetaPromocao {

	/** Largura da etiqueta: 36% do lado menor da imagem. */
	static final double LARGURA_RELATIVA = 0.36;
	/** Distância até as bordas: 4% do lado menor (a mesma margem do logo). */
	static final double MARGEM_RELATIVA = 0.04;

	private static final Color AMARELO = new Color(0xFFD60A);
	private static final Color VERMELHO = new Color(0xC62828);
	private static final Color VERMELHO_ESCURO = new Color(0x8E0000);
	private static final Color GRAFITE = new Color(0x333333);
	private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

	/**
	 * A promoção que a etiqueta anuncia.
	 *
	 * @param precoDe  preço normal (aparece riscado)
	 * @param precoPor preço promocional
	 * @param inicio   primeiro dia da promoção
	 * @param fim      último dia da promoção
	 * @param agendada a promoção ainda não começou: a etiqueta diz "a partir de"
	 */
	public record Oferta(BigDecimal precoDe, BigDecimal precoPor, LocalDate inicio, LocalDate fim, boolean agendada) {

		/** Desconto em % arredondado, ex.: de 129,90 por 99,90 → 23. */
		public int percentual() {
			return BigDecimal.ONE.subtract(precoPor.divide(precoDe, 4, RoundingMode.HALF_UP))
					.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
		}

		/** Texto do rodapé: "Válido até 31/10" ou, se ainda não começou, "De 25/10 a 31/10". */
		public String periodo() {
			return agendada ? "De " + DIA_MES.format(inicio) + " a " + DIA_MES.format(fim)
					: "Válido até " + DIA_MES.format(fim);
		}
	}

	/** O canto da etiqueta: embaixo, do lado oposto ao logo (com o logo em cima, embaixo do mesmo lado oposto). */
	public static PosicaoLogo canto(PosicaoLogo logo) {
		return switch (logo) {
			case SUP_ESQ, INF_ESQ -> PosicaoLogo.INF_DIR;
			case SUP_DIR, INF_DIR -> PosicaoLogo.INF_ESQ;
		};
	}

	/** Desenha a etiqueta e devolve a imagem em PNG. */
	public byte[] aplicar(byte[] imagem, Oferta oferta, PosicaoLogo posicaoLogo) {
		BufferedImage base = ler(imagem);
		BufferedImage resultado = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = resultado.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.drawImage(base, 0, 0, null);

			int ladoMenor = Math.min(base.getWidth(), base.getHeight());
			int largura = (int) Math.round(ladoMenor * LARGURA_RELATIVA);
			int altura = (int) Math.round(largura * 0.86);
			int margem = (int) Math.round(ladoMenor * MARGEM_RELATIVA);
			PosicaoLogo canto = canto(posicaoLogo);
			// O selo do percentual sai um pouco para fora da etiqueta, do lado da borda da imagem: reserva espaço
			int folgaSelo = (int) Math.round(largura * 0.12);
			boolean direita = canto == PosicaoLogo.INF_DIR;
			int x = direita ? base.getWidth() - largura - margem - folgaSelo : margem + folgaSelo;
			int y = base.getHeight() - altura - margem;
			desenhar(g, oferta, x, y, largura, altura, direita);
		} finally {
			g.dispose();
		}
		return png(resultado);
	}

	/**
	 * A etiqueta inteira, levemente inclinada como um cartaz colado. Tudo é medido em frações da largura (w),
	 * para ficar proporcional em qualquer tamanho de imagem.
	 */
	private static void desenhar(Graphics2D g, Oferta oferta, int x, int y, int w, int h, boolean seloADireita) {
		AffineTransform original = g.getTransform();
		g.rotate(Math.toRadians(-4), x + w / 2.0, y + h / 2.0);

		double raio = w * 0.08;
		// Sombra: a mesma forma, deslocada e translúcida
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
		g.setColor(Color.BLACK);
		g.fill(new RoundRectangle2D.Double(x + w * 0.03, y + w * 0.04, w, h, raio, raio));
		g.setComposite(AlphaComposite.SrcOver);

		// Cartão amarelo com borda vermelha
		RoundRectangle2D cartao = new RoundRectangle2D.Double(x, y, w, h, raio, raio);
		g.setColor(AMARELO);
		g.fill(cartao);
		g.setColor(VERMELHO);
		g.setStroke(new BasicStroke((float) (w * 0.025)));
		g.draw(cartao);

		// Faixa vermelha do topo com "OFERTA"
		int alturaFaixa = (int) Math.round(h * 0.24);
		g.setClip(cartao);
		g.fillRect(x, y, w, alturaFaixa);
		g.setClip(null);
		g.setColor(Color.WHITE);
		// A palavra fica nos 3/4 da faixa longe do selo, para ele não cobrir as letras
		int larguraTexto = (int) Math.round(w * 0.75);
		int xTexto = seloADireita ? x : x + w - larguraTexto;
		escreverCentralizado(g, "OFERTA", xTexto, y + alturaFaixa * 0.78, larguraTexto,
				fonte(g, "OFERTA", larguraTexto * 0.86, alturaFaixa * 0.8));

		// "De R$ 129,90" riscado
		int margemInterna = (int) Math.round(w * 0.08);
		String de = "De " + reais(oferta.precoDe());
		Font fonteDe = fonte(g, de, w - 2 * margemInterna, h * 0.11);
		g.setFont(fonteDe);
		FontMetrics mDe = g.getFontMetrics();
		int larguraDe = mDe.stringWidth(de);
		int xDe = x + (w - larguraDe) / 2;
		int yDe = (int) Math.round(y + alturaFaixa + h * 0.15);
		g.setColor(GRAFITE);
		g.drawString(de, xDe, yDe);
		g.setColor(VERMELHO);
		g.setStroke(new BasicStroke((float) (w * 0.012)));
		int meioDe = yDe - mDe.getAscent() / 3;
		g.drawLine(xDe - 2, meioDe, xDe + larguraDe + 2, meioDe);

		// Preço novo como nos cartazes de mercado: "R$" pequeno, reais grandes e centavos pequenos no alto
		desenharPreco(g, oferta.precoPor(), x, (int) Math.round(y + alturaFaixa + h * 0.52), w);

		// Período no rodapé
		String periodo = oferta.periodo();
		g.setColor(VERMELHO_ESCURO);
		escreverCentralizado(g, periodo, x, y + h - h * 0.07, w, fonte(g, periodo, w - 2 * margemInterna, h * 0.1));

		// Selo redondo com o percentual, saindo pela quina de cima, do lado da borda da imagem
		int diametro = (int) Math.round(w * 0.36);
		int xSelo = seloADireita ? x + w - diametro * 2 / 3 : x - diametro / 3;
		int ySelo = y - diametro / 3;
		g.setColor(VERMELHO_ESCURO);
		g.fillOval(xSelo + diametro / 20, ySelo + diametro / 20, diametro, diametro);
		g.setColor(VERMELHO);
		g.fillOval(xSelo, ySelo, diametro, diametro);
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke((float) (w * 0.012)));
		g.drawOval(xSelo + diametro / 12, ySelo + diametro / 12, diametro * 5 / 6, diametro * 5 / 6);
		String percentual = "-" + oferta.percentual() + "%";
		escreverCentralizado(g, percentual, xSelo, ySelo + diametro * 0.62, diametro,
				fonte(g, percentual, diametro * 0.66, diametro * 0.36));

		g.setTransform(original);
	}

	/** "R$ 99,90" com tamanhos diferentes, centralizado na largura w; "base" é a linha de base dos números. */
	private static void desenharPreco(Graphics2D g, BigDecimal preco, int x, int base, int w) {
		String[] partes = String.format(Locale.of("pt", "BR"), "%,.2f", preco).split(",");
		String reais = partes[0];
		String centavos = "," + partes[1];
		Font grande = fonte(g, reais, w * 0.58, w * 0.3);
		Font pequena = grande.deriveFont(grande.getSize2D() * 0.42f);

		g.setFont(pequena);
		FontMetrics mPequena = g.getFontMetrics();
		g.setFont(grande);
		FontMetrics mGrande = g.getFontMetrics();
		int espaco = (int) Math.round(w * 0.02);
		int total = mPequena.stringWidth("R$") + espaco + mGrande.stringWidth(reais) + mPequena.stringWidth(centavos);
		int cursor = x + (w - total) / 2;

		g.setColor(VERMELHO);
		g.setFont(pequena);
		g.drawString("R$", cursor, base);
		cursor += mPequena.stringWidth("R$") + espaco;
		g.setFont(grande);
		g.drawString(reais, cursor, base);
		cursor += mGrande.stringWidth(reais);
		g.setFont(pequena);
		// Centavos alinhados pelo alto dos números grandes
		g.drawString(centavos, cursor, base - mGrande.getAscent() + mPequena.getAscent() + (int) (w * 0.02));
	}

	/** A maior fonte em negrito (até a altura máxima) em que o texto cabe na largura. */
	private static Font fonte(Graphics2D g, String texto, double larguraMaxima, double alturaMaxima) {
		float tamanho = (float) alturaMaxima;
		Font fonte = new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(tamanho);
		while (tamanho > 6 && g.getFontMetrics(fonte).stringWidth(texto) > larguraMaxima) {
			tamanho -= 1;
			fonte = fonte.deriveFont(tamanho);
		}
		return fonte;
	}

	private static void escreverCentralizado(Graphics2D g, String texto, int x, double linhaBase, int w, Font fonte) {
		g.setFont(fonte);
		int largura = g.getFontMetrics().stringWidth(texto);
		g.drawString(texto, x + (w - largura) / 2, (int) Math.round(linhaBase));
	}

	private static String reais(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor).replace(' ', ' ');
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
