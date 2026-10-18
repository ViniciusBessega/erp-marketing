package erp_marketing.backend.comum.imagem;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import erp_marketing.backend.configuracao.entity.PosicaoLogo;

/** RF11, RN20: o logo é desenhado pelo sistema no canto configurado. */
class SobrepositorLogoTest {

	private final SobrepositorLogo sobrepositor = new SobrepositorLogo();

	@ParameterizedTest
	@EnumSource(PosicaoLogo.class)
	void desenhaOLogoNoCantoConfiguradoESoNele(PosicaoLogo posicao) throws IOException {
		byte[] fundo = imagem(1000, 1000, Color.BLUE);
		byte[] logo = imagem(100, 100, Color.RED);

		BufferedImage resultado = ler(sobrepositor.aplicar(fundo, logo, posicao));

		// Logo de 200 px (20% de 1000) a 40 px (4%) das bordas: o centro dele fica a 140 px das bordas
		int perto = 140;
		int longe = 1000 - 140;
		boolean esquerda = posicao == PosicaoLogo.SUP_ESQ || posicao == PosicaoLogo.INF_ESQ;
		boolean cima = posicao == PosicaoLogo.SUP_ESQ || posicao == PosicaoLogo.SUP_DIR;
		int x = esquerda ? perto : longe;
		int y = cima ? perto : longe;
		assertThat(new Color(resultado.getRGB(x, y))).isEqualTo(Color.RED);
		// O canto oposto e o centro continuam com a imagem da IA
		assertThat(new Color(resultado.getRGB(esquerda ? longe : perto, cima ? longe : perto))).isEqualTo(Color.BLUE);
		assertThat(new Color(resultado.getRGB(500, 500))).isEqualTo(Color.BLUE);
	}

	@Test
	void tamanhoDoLogoSegueOLadoMenorParaFicarIgualNoStories() throws IOException {
		byte[] stories = imagem(1080, 1920, Color.BLUE);
		byte[] logoLargo = imagem(400, 100, Color.RED);

		BufferedImage resultado = ler(sobrepositor.aplicar(stories, logoLargo, PosicaoLogo.SUP_ESQ));

		// 20% de 1080 = 216 px de largura (o logo é largo); a altura acompanha a proporção: 54 px
		int margem = (int) Math.round(1080 * 0.04);
		assertThat(new Color(resultado.getRGB(margem + 210, margem + 50))).isEqualTo(Color.RED);
		assertThat(new Color(resultado.getRGB(margem + 225, margem + 25))).isEqualTo(Color.BLUE);
		assertThat(new Color(resultado.getRGB(margem + 100, margem + 60))).isEqualTo(Color.BLUE);
		assertThat(resultado.getHeight()).isEqualTo(1920);
	}

	@Test
	void semLogoAImagemVoltaIgualEmPng() throws IOException {
		byte[] fundo = imagem(300, 300, Color.GREEN);

		byte[] resultado = sobrepositor.aplicar(fundo, null, PosicaoLogo.INF_DIR);

		BufferedImage lida = ler(resultado);
		assertThat(lida.getWidth()).isEqualTo(300);
		assertThat(new Color(lida.getRGB(280, 280))).isEqualTo(Color.GREEN);
		// Assinatura do PNG
		assertThat(resultado[1]).isEqualTo((byte) 'P');
	}

	@Test
	void transparenciaDoLogoDeixaAparecerAImagemDeBaixo() throws IOException {
		byte[] fundo = imagem(1000, 1000, Color.BLUE);
		BufferedImage logo = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB); // todo transparente
		Graphics2D g = logo.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(40, 40, 20, 20); // só um quadrado vermelho no meio
		g.dispose();

		BufferedImage resultado = ler(sobrepositor.aplicar(fundo, png(logo), PosicaoLogo.SUP_ESQ));

		assertThat(new Color(resultado.getRGB(140, 140))).isEqualTo(Color.RED);
		assertThat(new Color(resultado.getRGB(50, 50))).isEqualTo(Color.BLUE);
	}

	static byte[] imagem(int largura, int altura, Color cor) throws IOException {
		BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		g.setColor(cor);
		g.fillRect(0, 0, largura, altura);
		g.dispose();
		return png(imagem);
	}

	private static byte[] png(BufferedImage imagem) throws IOException {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(imagem, "png", saida);
		return saida.toByteArray();
	}

	private static BufferedImage ler(byte[] bytes) throws IOException {
		return ImageIO.read(new ByteArrayInputStream(bytes));
	}

}
