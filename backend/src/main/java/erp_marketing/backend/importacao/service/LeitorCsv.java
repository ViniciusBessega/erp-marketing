package erp_marketing.backend.importacao.service;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import erp_marketing.backend.comum.erro.NegocioException;

/**
 * Lê o arquivo CSV (RF35) e devolve as linhas de dados com os valores por coluna.
 * <ul>
 * <li>Codificação: UTF-8 (com ou sem BOM); se o arquivo não for UTF-8 válido, lê como Windows-1252,
 * que é o "CSV" salvo pelo Excel em português.</li>
 * <li>Separador: ";" ou ",", o que aparecer mais no cabeçalho.</li>
 * <li>Cabeçalho: nomes comparados sem acentos e sem diferenciar maiúsculas; espaços viram "_".</li>
 * </ul>
 * Problemas no arquivo como um todo (vazio, cabeçalho errado) lançam {@link NegocioException}: não há
 * linha a quem atribuir o erro.
 */
public final class LeitorCsv {

	/** Limite de linhas de dados por arquivo, para a validação responder em tempo razoável. */
	public static final int MAXIMO_LINHAS = 10_000;

	private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

	private LeitorCsv() {
	}

	/**
	 * @param colunas      colunas aceitas (nomes já normalizados, ex.: "data_nascimento")
	 * @param obrigatorias colunas que precisam estar no cabeçalho
	 */
	public static List<LinhaCsv> ler(byte[] conteudo, List<String> colunas, List<String> obrigatorias) {
		String texto = decodificar(conteudo);
		if (texto.isBlank()) {
			throw new NegocioException("O arquivo está vazio.");
		}
		char separador = separador(texto);
		CSVFormat formato = CSVFormat.DEFAULT.builder()
				.setDelimiter(separador)
				.setIgnoreEmptyLines(false) // mantém a contagem de registros igual à numeração das linhas
				.get();

		List<LinhaCsv> linhas = new ArrayList<>();
		try (CSVParser parser = CSVParser.parse(new StringReader(texto), formato)) {
			List<String> cabecalho = null;
			for (CSVRecord registro : parser) {
				if (cabecalho == null) {
					cabecalho = cabecalho(registro, colunas, obrigatorias);
					continue;
				}
				if (vazio(registro)) {
					continue;
				}
				if (linhas.size() == MAXIMO_LINHAS) {
					throw new NegocioException("O arquivo tem mais de " + MAXIMO_LINHAS
							+ " linhas. Divida-o em arquivos menores.");
				}
				linhas.add(linha(registro, cabecalho));
			}
		} catch (IOException | java.io.UncheckedIOException e) {
			throw new NegocioException("Não foi possível ler o arquivo CSV: verifique se há aspas sem fechar.");
		}
		if (linhas.isEmpty()) {
			throw new NegocioException("O arquivo não tem linhas de dados, só o cabeçalho.");
		}
		return linhas;
	}

	/** Nome de coluna na forma usada pelo sistema: "Data de Nascimento" → "data_de_nascimento". */
	public static String normalizarColuna(String nome) {
		return ConversorCampos.normalizar(nome).replace(' ', '_');
	}

	private static String decodificar(byte[] conteudo) {
		String texto;
		try {
			// REPORT faz o decodificador falhar em bytes inválidos, em vez de trocá-los por "?"
			texto = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(conteudo))
					.toString();
		} catch (CharacterCodingException e) {
			texto = new String(conteudo, WINDOWS_1252);
		}
		return texto.startsWith("﻿") ? texto.substring(1) : texto; // tira o BOM
	}

	/** O separador é o que aparece mais vezes na primeira linha (o cabeçalho). */
	private static char separador(String texto) {
		int fim = texto.indexOf('\n');
		String primeira = fim < 0 ? texto : texto.substring(0, fim);
		long pontoEVirgula = primeira.chars().filter(c -> c == ';').count();
		long virgula = primeira.chars().filter(c -> c == ',').count();
		return pontoEVirgula >= virgula ? ';' : ',';
	}

	private static List<String> cabecalho(CSVRecord registro, List<String> colunas, List<String> obrigatorias) {
		List<String> cabecalho = new ArrayList<>();
		Set<String> vistas = new LinkedHashSet<>();
		for (String nome : registro) {
			String coluna = normalizarColuna(nome);
			if (coluna.isEmpty()) {
				cabecalho.add(""); // coluna sem nome: ignorada (ex.: ";" sobrando no fim da linha)
				continue;
			}
			if (!colunas.contains(coluna)) {
				throw new NegocioException("Coluna desconhecida no cabeçalho: \"" + nome.trim()
						+ "\". As colunas aceitas são: " + String.join(", ", colunas) + ".");
			}
			if (!vistas.add(coluna)) {
				throw new NegocioException("A coluna \"" + coluna + "\" aparece duas vezes no cabeçalho.");
			}
			cabecalho.add(coluna);
		}
		List<String> faltando = obrigatorias.stream().filter(c -> !vistas.contains(c)).toList();
		if (!faltando.isEmpty()) {
			throw new NegocioException("Faltam colunas obrigatórias no cabeçalho: " + String.join(", ", faltando)
					+ ". Baixe o modelo para ver o formato esperado.");
		}
		return cabecalho;
	}

	private static boolean vazio(CSVRecord registro) {
		for (String valor : registro) {
			if (!valor.isBlank()) {
				return false;
			}
		}
		return true;
	}

	private static LinhaCsv linha(CSVRecord registro, List<String> cabecalho) {
		Map<String, String> valores = new HashMap<>();
		for (int i = 0; i < cabecalho.size() && i < registro.size(); i++) {
			String valor = registro.get(i).trim();
			if (!cabecalho.get(i).isEmpty() && !valor.isEmpty()) {
				valores.put(cabecalho.get(i), valor);
			}
		}
		// getRecordNumber começa em 1 no cabeçalho, igual à numeração de linhas de uma planilha
		return new LinhaCsv((int) registro.getRecordNumber(), valores);
	}

}
