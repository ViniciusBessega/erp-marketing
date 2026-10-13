package erp_marketing.backend.comum.imagem;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class RedimensionadorImagemTest {

	private final RedimensionadorImagem redimensionador = new RedimensionadorImagem();

	@Test
	void reduzMantendoAProporcao() throws Exception {
		BufferedImage resultado = reduzir(imagem(800, 400, "jpg"), 96);
		assertThat(resultado.getWidth()).isEqualTo(96);
		assertThat(resultado.getHeight()).isEqualTo(48);
	}

	@Test
	void naoAmpliaImagemPequena() throws Exception {
		BufferedImage resultado = reduzir(imagem(40, 60, "png"), 96);
		assertThat(resultado.getWidth()).isEqualTo(40);
		assertThat(resultado.getHeight()).isEqualTo(60);
	}

	private BufferedImage reduzir(byte[] original, int lado) throws Exception {
		byte[] png = redimensionador.reduzirParaPng(original, lado);
		return ImageIO.read(new ByteArrayInputStream(png));
	}

	private static byte[] imagem(int largura, int altura, String formato) throws Exception {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB), formato, saida);
		return saida.toByteArray();
	}

}
