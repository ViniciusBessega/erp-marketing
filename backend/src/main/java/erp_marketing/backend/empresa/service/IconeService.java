package erp_marketing.backend.empresa.service;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

import erp_marketing.backend.empresa.entity.CorMarca;
import erp_marketing.backend.empresa.entity.Empresa;
import erp_marketing.backend.empresa.entity.PapelCor;
import erp_marketing.backend.empresa.repository.EmpresaRepository;

/**
 * Ícones do site gerados a partir do logo da empresa, com Java2D:
 * <ul>
 * <li>favicon e ícones do Android: quadrados, com fundo transparente (o logo mantém a transparência);</li>
 * <li>ícone do iOS (apple-touch-icon): fundo branco opaco e margem maior, porque o iOS pinta de preto as partes
 * transparentes e arredonda os cantos sozinho.</li>
 * </ul>
 * Sem logo cadastrado, desenha a inicial do nome da empresa sobre a cor primária da marca.
 */
@Service
public class IconeService {

	/** Nome e cor usados quando a empresa ainda não foi cadastrada. */
	public static final String NOME_PADRAO = "ERP Marketing";
	private static final String COR_PADRAO = "#1976D2";

	private final EmpresaRepository empresaRepository;

	public IconeService(EmpresaRepository empresaRepository) {
		this.empresaRepository = empresaRepository;
	}

	/** O que é preciso da empresa para desenhar os ícones e montar o manifest. */
	public record Marca(String nome, String corPrimaria, byte[] logo) {

		/** Identifica o conteúdo: muda quando o logo, o nome ou a cor mudam (usado no ETag). */
		public String versao() {
			String logoHash = logo == null ? "sem-logo" : DigestUtils.md5DigestAsHex(logo);
			return DigestUtils.md5DigestAsHex((nome + "|" + corPrimaria + "|" + logoHash).getBytes(StandardCharsets.UTF_8));
		}

	}

	@Transactional(readOnly = true)
	public Marca marca() {
		return empresaRepository.findById(Empresa.ID_UNICO)
				.map(e -> new Marca(e.getNome(), corPrimaria(e), e.getLogo()))
				.orElse(new Marca(NOME_PADRAO, COR_PADRAO, null));
	}

	/**
	 * Desenha o ícone quadrado em PNG.
	 *
	 * @param apple true = ícone do iOS (fundo branco opaco e margem maior)
	 */
	public byte[] desenhar(Marca marca, int tamanho, boolean apple) {
		BufferedImage icone = new BufferedImage(tamanho, tamanho, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icone.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			BufferedImage logo = lerLogo(marca.logo());
			if (logo != null) {
				desenharLogo(g, logo, tamanho, apple);
			} else {
				desenharInicial(g, marca, tamanho, apple);
			}
		} finally {
			g.dispose();
		}
		return paraPng(icone);
	}

	/** Logo centralizado, mantendo a proporção. */
	private static void desenharLogo(Graphics2D g, BufferedImage logo, int tamanho, boolean apple) {
		if (apple) {
			g.setColor(Color.WHITE);
			g.fillRect(0, 0, tamanho, tamanho);
		}
		// Margem: 12% no iOS (o sistema arredonda os cantos); pequena nos demais, para o logo aparecer grande
		int margem = (int) Math.round(tamanho * (apple ? 0.12 : 0.04));
		int area = tamanho - 2 * margem;
		double escala = Math.min((double) area / logo.getWidth(), (double) area / logo.getHeight());
		int largura = Math.max(1, (int) Math.round(logo.getWidth() * escala));
		int altura = Math.max(1, (int) Math.round(logo.getHeight() * escala));
		// SCALE_SMOOTH faz a média dos pixels: fica nítido mesmo reduzindo um logo grande para 32 px
		Image reduzido = logo.getScaledInstance(largura, altura, Image.SCALE_SMOOTH);
		g.drawImage(reduzido, (tamanho - largura) / 2, (tamanho - altura) / 2, null);
	}

	/** Sem logo: quadrado na cor primária com a inicial do nome da empresa. */
	private static void desenharInicial(Graphics2D g, Marca marca, int tamanho, boolean apple) {
		Color fundo = Color.decode(marca.corPrimaria());
		g.setColor(fundo);
		if (apple) {
			g.fillRect(0, 0, tamanho, tamanho);
		} else {
			int raio = tamanho / 4;
			g.fillRoundRect(0, 0, tamanho, tamanho, raio, raio);
		}
		String inicial = marca.nome().isBlank() ? "E" : marca.nome().trim().substring(0, 1).toUpperCase();
		try {
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, (int) Math.round(tamanho * 0.6)));
			FontMetrics medidas = g.getFontMetrics();
			int x = (tamanho - medidas.stringWidth(inicial)) / 2;
			int y = (tamanho - medidas.getHeight()) / 2 + medidas.getAscent();
			g.setColor(corDoTextoSobre(fundo));
			g.drawString(inicial, x, y);
		} catch (RuntimeException | Error e) {
			// Servidor sem fontes instaladas (ex.: imagem Docker mínima): fica só o quadrado colorido
		}
	}

	/** Branco sobre cores escuras, quase preto sobre cores claras (luminância relativa). */
	static Color corDoTextoSobre(Color fundo) {
		double luminancia = (0.299 * fundo.getRed() + 0.587 * fundo.getGreen() + 0.114 * fundo.getBlue()) / 255;
		return luminancia > 0.6 ? new Color(0x21, 0x21, 0x21) : Color.WHITE;
	}

	private static String corPrimaria(Empresa e) {
		return e.getCores().stream()
				.filter(c -> c.getPapel() == PapelCor.PRIMARIA)
				.map(CorMarca::getHex)
				.findFirst()
				.orElse(COR_PADRAO);
	}

	private static BufferedImage lerLogo(byte[] bytes) {
		if (bytes == null) {
			return null;
		}
		try {
			return ImageIO.read(new ByteArrayInputStream(bytes)); // JPEG, PNG e WebP (TwelveMonkeys)
		} catch (IOException e) {
			return null; // logo ilegível: usa a inicial
		}
	}

	private static byte[] paraPng(BufferedImage imagem) {
		try {
			ByteArrayOutputStream saida = new ByteArrayOutputStream();
			ImageIO.write(imagem, "png", saida);
			return saida.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível gerar o ícone.", e);
		}
	}

}
