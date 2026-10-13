package erp_marketing.backend.empresa.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.empresa.service.IconeService.Marca;

/** Desenho dos ícones do site (sem banco: o repositório não é usado por desenhar()). */
class IconeServiceTest {

	IconeService service = new IconeService(null);

	@Test
	void faviconComLogoTransparenteMantemATransparenciaNosCantos() throws Exception {
		BufferedImage icone = ler(service.desenhar(new Marca("Loja", "#FF0000", logoRedondo()), 32, false));
		assertThat(icone.getWidth()).isEqualTo(32);
		assertThat(icone.getHeight()).isEqualTo(32);
		assertThat(alfa(icone, 0, 0)).isZero(); // canto transparente
		assertThat(alfa(icone, 16, 16)).isEqualTo(255); // centro do logo
	}

	@Test
	void iconeDoIosEhOpacoComFundoBranco() throws Exception {
		BufferedImage icone = ler(service.desenhar(new Marca("Loja", "#FF0000", logoRedondo()), 180, true));
		assertThat(icone.getWidth()).isEqualTo(180);
		assertThat(alfa(icone, 0, 0)).isEqualTo(255);
		assertThat(icone.getRGB(0, 0) & 0xFFFFFF).isEqualTo(0xFFFFFF);
	}

	@Test
	void semLogoUsaACorPrimaria() throws Exception {
		BufferedImage icone = ler(service.desenhar(new Marca("Bazar", "#00AA00", null), 180, true));
		assertThat(icone.getRGB(2, 2) & 0xFFFFFF).isEqualTo(0x00AA00);
	}

	@Test
	void versaoMudaQuandoOLogoMuda() {
		assertThat(new Marca("Loja", "#FF0000", new byte[] { 1 }).versao())
				.isNotEqualTo(new Marca("Loja", "#FF0000", new byte[] { 2 }).versao())
				.isEqualTo(new Marca("Loja", "#FF0000", new byte[] { 1 }).versao());
	}

	@Test
	void textoBrancoSobreCorEscuraEEscuroSobreCorClara() {
		assertThat(IconeService.corDoTextoSobre(new Color(0x19, 0x76, 0xD2))).isEqualTo(Color.WHITE);
		assertThat(IconeService.corDoTextoSobre(Color.YELLOW)).isNotEqualTo(Color.WHITE);
	}

	/** Círculo azul de 200×100 px sobre fundo transparente (PNG). */
	private static byte[] logoRedondo() throws Exception {
		BufferedImage logo = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = logo.createGraphics();
		g.setColor(Color.BLUE);
		g.fillOval(50, 0, 100, 100);
		g.dispose();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(logo, "png", saida);
		return saida.toByteArray();
	}

	private static BufferedImage ler(byte[] png) throws Exception {
		return ImageIO.read(new ByteArrayInputStream(png));
	}

	private static int alfa(BufferedImage imagem, int x, int y) {
		return imagem.getRGB(x, y) >>> 24;
	}

}
