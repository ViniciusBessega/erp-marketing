package erp_marketing.backend.iaexterna;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * IA externa falsa (provedor "falso", o padrão): não chama a internet. Desenha com Java2D um placeholder na
 * proporção pedida, com a foto do produto no centro, a primeira cor do prompt no fundo, o letreiro pedido no
 * alto e o logo enviado no canto preferido (como o Gemini comporia), e devolve uma legenda fixa. Serve para
 * desenvolver e testar sem chave de API.
 * <p>
 * Com app.ia-externa.falso.simular, imita uma falha do Gemini, lançando exatamente a mesma
 * {@link FalhaIaExternaException} (mesma mensagem e mesma flag de passageira) que o {@link GeradorGemini} lançaria.
 */
@Component
@ConditionalOnProperty(name = "app.ia-externa.provedor", havingValue = "falso", matchIfMissing = true)
public class GeradorFalso implements GeradorConteudoExterno {

	private static final Logger log = LoggerFactory.getLogger(GeradorFalso.class);
	public static final String LEGENDA = "Legenda de teste gerada pela IA externa simulada. Este texto é sempre "
			+ "o mesmo: troque IA_EXTERNA_PROVEDOR para gemini no .env para gerar com a IA de verdade. #teste";
	private static final Pattern COR_HEX = Pattern.compile("#[0-9A-Fa-f]{6}");
	/** O letreiro que o PromptIaExterna pede para escrever na imagem (entre aspas, depois desta frase). */
	private static final Pattern LETREIRO = Pattern.compile("exatamente este letreiro em português: \"([^\"]+)\"");
	/** O canto preferido para o logo, que o PromptIaExterna informa. */
	private static final Pattern CANTO_LOGO = Pattern.compile("De preferência no canto (superior|inferior) (esquerdo|direito)");
	/** Logo do placeholder: cabe num quadrado de 20% da largura, a 4% das bordas. */
	static final double TAMANHO_LOGO = 0.20;
	static final double MARGEM_LOGO = 0.04;
	/** Na simulação de tempo esgotado, espera um pouco (e não os 90 s) para o teste no navegador não demorar. */
	private static final long ESPERA_TIMEOUT_SIMULADO_MS = 2000;

	private final PropriedadesIaExterna propriedades;
	/** volatile: os testes trocam a simulação enquanto a fila da IA externa lê o valor em outra thread. */
	private volatile SimulacaoFalso simulacao;

	public GeradorFalso(PropriedadesIaExterna propriedades) {
		this.propriedades = propriedades;
		this.simulacao = propriedades.simulacao();
		if (simulacao != SimulacaoFalso.NENHUM) {
			log.warn("IA externa falsa simulando a falha \"{}\" em toda geração.", simulacao);
		}
	}

	/** Troca a falha simulada (usado pelos testes). */
	public void simular(SimulacaoFalso simulacao) {
		this.simulacao = simulacao;
	}

	@Override
	public String provedor() {
		return "falso";
	}

	@Override
	public void verificarConfiguracao() {
		// Nada a configurar
	}

	@Override
	public ConteudoGerado gerar(PedidoConteudo pedido) {
		switch (simulacao) {
			case ERRO_TRANSITORIO -> throw FalhaIaExternaException.indisponivel(503);
			case TIMEOUT -> {
				esperar();
				throw FalhaIaExternaException.tempoEsgotado(propriedades.timeoutSegundos());
			}
			case SEM_IMAGEM -> {
				// Como no Gemini: só falta imagem quando ela foi pedida
				if (pedido.comImagem()) {
					throw FalhaIaExternaException.semImagem("STOP");
				}
			}
			case COTA_ESGOTADA -> throw FalhaIaExternaException.cotaEsgotada(true);
			case CHAVE_INVALIDA -> throw FalhaIaExternaException.chaveInvalida();
			case NENHUM -> {
				// segue normalmente
			}
		}
		if (!pedido.comImagem()) {
			return new ConteudoGerado(LEGENDA, null, null);
		}
		return new ConteudoGerado(LEGENDA, placeholder(pedido), MediaType.IMAGE_PNG_VALUE);
	}

	/** 1080 x 1350 (feed, 4:5) ou 1080 x 1920 (stories, 9:16), com a foto do produto ocupando até 70% da largura. */
	private static byte[] placeholder(PedidoConteudo pedido) {
		int largura = 1080;
		int altura = "9:16".equals(pedido.proporcao()) ? 1920 : 1350;
		BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g.setColor(primeiraCor(pedido.prompt()));
			g.fillRect(0, 0, largura, altura);

			BufferedImage produto = ImageIO.read(new ByteArrayInputStream(pedido.imagemReferencia()));
			if (produto != null) {
				double escala = Math.min(0.7 * largura / produto.getWidth(), 0.6 * altura / produto.getHeight());
				int w = (int) Math.round(produto.getWidth() * escala);
				int h = (int) Math.round(produto.getHeight() * escala);
				int x = (largura - w) / 2;
				int y = (altura - h) / 2;
				g.setColor(Color.WHITE);
				g.fillRect(x - 12, y - 12, w + 24, h + 24);
				g.drawImage(produto, x, y, w, h, null);
			}

			g.setColor(Color.WHITE);
			g.setStroke(new BasicStroke(6));
			g.drawRect(20, 20, largura - 40, altura - 40);
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 44));
			FontMetrics medidas = g.getFontMetrics();
			String texto = "Imagem de teste (IA externa simulada)";
			g.drawString(texto, (largura - medidas.stringWidth(texto)) / 2, altura - 80);

			String letreiro = letreiro(pedido.prompt());
			if (letreiro != null) {
				desenharLetreiro(g, letreiro, largura, altura);
			}
			if (pedido.logo() != null) {
				desenharLogo(g, ImageIO.read(new ByteArrayInputStream(pedido.logo())), pedido.prompt(), largura, altura);
			}

			ByteArrayOutputStream saida = new ByteArrayOutputStream();
			ImageIO.write(imagem, "png", saida);
			return saida.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} finally {
			g.dispose();
		}
	}

	/** O letreiro pedido no prompt; nulo se o briefing não tiver letreiro. */
	static String letreiro(String prompt) {
		Matcher m = LETREIRO.matcher(prompt == null ? "" : prompt);
		return m.find() ? m.group(1) : null;
	}

	/**
	 * Letreiro no alto, como peça gráfica (imitando o que o prompt pede à IA de verdade): caixa escura arredondada
	 * e levemente inclinada, texto branco em caixa alta e uma faixa de destaque embaixo. A fonte começa grande e
	 * diminui até o texto caber em 80% da largura.
	 */
	private static void desenharLetreiro(Graphics2D g, String letreiro, int largura, int altura) {
		String texto = letreiro.toUpperCase();
		int tamanho = 96;
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, tamanho));
		while (tamanho > 32 && g.getFontMetrics().stringWidth(texto) > largura * 0.8) {
			tamanho -= 4;
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, tamanho));
		}
		FontMetrics medidas = g.getFontMetrics();
		int w = medidas.stringWidth(texto) + 80;
		int h = medidas.getHeight() + 40;
		int x = (largura - w) / 2;
		int y = altura / 10;

		AffineTransform original = g.getTransform();
		g.rotate(Math.toRadians(-3), x + w / 2.0, y + h / 2.0);
		g.setColor(new Color(0, 0, 0, 90)); // sombra
		g.fillRoundRect(x + 10, y + 12, w, h, 30, 30);
		g.setColor(new Color(0x212121));
		g.fillRoundRect(x, y, w, h, 30, 30);
		g.setColor(new Color(0xFFD60A)); // faixa de destaque
		g.fillRoundRect(x + 40, y + h - 14, w - 80, 10, 10, 10);
		g.setColor(Color.WHITE);
		g.drawString(texto, x + 40, y + 16 + medidas.getAscent());
		g.setTransform(original);
	}

	/**
	 * O logo enviado, sem alterar, cabendo num quadrado de 20% da largura, no canto que o prompt prefere (sem
	 * canto no prompt, no inferior direito).
	 */
	private static void desenharLogo(Graphics2D g, BufferedImage logo, String prompt, int largura, int altura) {
		Matcher m = CANTO_LOGO.matcher(prompt == null ? "" : prompt);
		boolean achou = m.find();
		boolean emCima = achou && m.group(1).equals("superior");
		boolean aEsquerda = achou && m.group(2).equals("esquerdo");
		double limite = largura * TAMANHO_LOGO;
		double escala = Math.min(limite / logo.getWidth(), limite / logo.getHeight());
		int w = (int) Math.round(logo.getWidth() * escala);
		int h = (int) Math.round(logo.getHeight() * escala);
		int margem = (int) Math.round(largura * MARGEM_LOGO);
		int x = aEsquerda ? margem : largura - w - margem;
		int y = emCima ? margem : altura - h - margem;
		g.drawImage(logo, x, y, w, h, null);
	}

	/** A primeira cor #RRGGBB do prompt (a primária da marca); sem cor, cinza. */
	private static Color primeiraCor(String prompt) {
		Matcher m = COR_HEX.matcher(prompt == null ? "" : prompt);
		return m.find() ? Color.decode(m.group()) : new Color(0x9E9E9E);
	}

	private static void esperar() {
		try {
			Thread.sleep(ESPERA_TIMEOUT_SIMULADO_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

}
