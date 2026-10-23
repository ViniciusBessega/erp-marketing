package erp_marketing.backend.comum.imagem;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.comum.imagem.EtiquetaPromocao.Oferta;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;

/** Etiqueta de oferta desenhada pelo sistema: canto oposto ao logo, percentual e período corretos. */
class EtiquetaPromocaoTest {

	private static final Oferta VIGENTE = new Oferta(new BigDecimal("129.90"), new BigDecimal("99.90"),
			LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 31), false);

	@Test
	void percentualEPeriodo() {
		assertThat(VIGENTE.percentual()).isEqualTo(23);
		assertThat(VIGENTE.periodo()).isEqualTo("Válido até 31/10");
		Oferta agendada = new Oferta(new BigDecimal("100.00"), new BigDecimal("85.00"), LocalDate.of(2026, 11, 2),
				LocalDate.of(2026, 11, 8), true);
		assertThat(agendada.percentual()).isEqualTo(15);
		assertThat(agendada.periodo()).isEqualTo("De 02/11 a 08/11");
	}

	@Test
	void ficaEmbaixoDoLadoOpostoAoLogo() {
		assertThat(EtiquetaPromocao.canto(PosicaoLogo.INF_DIR)).isEqualTo(PosicaoLogo.INF_ESQ);
		assertThat(EtiquetaPromocao.canto(PosicaoLogo.SUP_DIR)).isEqualTo(PosicaoLogo.INF_ESQ);
		assertThat(EtiquetaPromocao.canto(PosicaoLogo.INF_ESQ)).isEqualTo(PosicaoLogo.INF_DIR);
		assertThat(EtiquetaPromocao.canto(PosicaoLogo.SUP_ESQ)).isEqualTo(PosicaoLogo.INF_DIR);
	}

	@Test
	void desenhaAEtiquetaNoCantoCertoESoNele() throws IOException {
		byte[] fundo = imagem(1000, 1000, Color.BLUE);

		// Logo embaixo à direita: a etiqueta vai embaixo à esquerda
		BufferedImage resultado = ler(new EtiquetaPromocao().aplicar(fundo, VIGENTE, PosicaoLogo.INF_DIR));

		assertThat(contarAmarelos(resultado, 0, 600, 500, 1000)).as("etiqueta embaixo à esquerda").isGreaterThan(20_000);
		assertThat(contarAmarelos(resultado, 500, 600, 1000, 1000)).as("canto do logo livre").isZero();
		assertThat(contarAmarelos(resultado, 0, 0, 1000, 500)).as("metade de cima livre").isZero();
	}

	private static int contarAmarelos(BufferedImage imagem, int x0, int y0, int x1, int y1) {
		int total = 0;
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				Color c = new Color(imagem.getRGB(x, y));
				if (c.getRed() > 230 && c.getGreen() > 190 && c.getBlue() < 60) {
					total++;
				}
			}
		}
		return total;
	}

	private static byte[] imagem(int largura, int altura, Color cor) throws IOException {
		BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		g.setColor(cor);
		g.fillRect(0, 0, largura, altura);
		g.dispose();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(imagem, "png", saida);
		return saida.toByteArray();
	}

	private static BufferedImage ler(byte[] bytes) throws IOException {
		return ImageIO.read(new ByteArrayInputStream(bytes));
	}

}
