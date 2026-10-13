package erp_marketing.backend.comum.imagem;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.comum.erro.NegocioException;

/**
 * Valida imagens enviadas pelo usuário (RNF08): JPEG, PNG ou WebP, até 5 MB.
 * O formato é descoberto lendo o próprio arquivo com o ImageIO (o plugin TwelveMonkeys habilita WebP),
 * sem confiar no Content-Type ou na extensão informados pelo navegador.
 */
@Component
public class ValidadorImagem {

	public static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;

	/** Bytes da imagem e o tipo MIME real detectado. */
	public record ImagemValidada(byte[] bytes, String mime) {
	}

	public ImagemValidada validar(MultipartFile arquivo) {
		if (arquivo == null || arquivo.isEmpty()) {
			throw new NegocioException("Selecione um arquivo de imagem.");
		}
		if (arquivo.getSize() > TAMANHO_MAXIMO) {
			throw new NegocioException("A imagem deve ter no máximo 5 MB.");
		}
		try {
			return validar(arquivo.getBytes());
		} catch (IOException e) {
			throw new NegocioException("Não foi possível ler o arquivo enviado.");
		}
	}

	public ImagemValidada validar(byte[] bytes) {
		if (bytes.length > TAMANHO_MAXIMO) {
			throw new NegocioException("A imagem deve ter no máximo 5 MB.");
		}
		try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
			if (!leitores.hasNext()) {
				throw formatoInvalido();
			}
			ImageReader leitor = leitores.next();
			try {
				String mime = mimeDoFormato(leitor.getFormatName());
				if (mime == null) {
					throw formatoInvalido();
				}
				// Decodifica a imagem de fato, para recusar arquivos corrompidos
				leitor.setInput(entrada);
				leitor.read(0);
				return new ImagemValidada(bytes, mime);
			} finally {
				leitor.dispose();
			}
		} catch (IOException | RuntimeException e) {
			if (e instanceof NegocioException ne) {
				throw ne;
			}
			throw new NegocioException("O arquivo não é uma imagem válida ou está corrompido.");
		}
	}

	private static String mimeDoFormato(String formato) {
		return switch (formato.toLowerCase()) {
			case "jpeg", "jpg" -> "image/jpeg";
			case "png" -> "image/png";
			case "webp" -> "image/webp";
			default -> null;
		};
	}

	private static NegocioException formatoInvalido() {
		return new NegocioException("Formato de imagem não aceito. Use JPEG, PNG ou WebP.");
	}

}
