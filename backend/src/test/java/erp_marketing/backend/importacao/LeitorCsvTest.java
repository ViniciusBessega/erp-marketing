package erp_marketing.backend.importacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.importacao.service.LeitorCsv;
import erp_marketing.backend.importacao.service.LinhaCsv;

class LeitorCsvTest {

	private static final List<String> COLUNAS = List.of("nome", "data_nascimento", "cidade");
	private static final List<String> OBRIGATORIAS = List.of("nome");

	@Test
	void lePontoEVirgulaComBomECabecalhoComAcentosEMaiusculas() {
		String csv = "﻿Nome;Data Nascimento;Cidade\r\nMaria;15/03/1990;Porto Alegre\r\n";

		List<LinhaCsv> linhas = ler(csv.getBytes(StandardCharsets.UTF_8));

		assertThat(linhas).hasSize(1);
		assertThat(linhas.get(0).numero()).isEqualTo(2);
		assertThat(linhas.get(0).valor("data_nascimento")).isEqualTo("15/03/1990");
		assertThat(linhas.get(0).valor("cidade")).isEqualTo("Porto Alegre");
	}

	@Test
	void leVirgulaComAspasEMantemANumeracaoDasLinhasPulandoLinhasEmBranco() {
		String csv = "nome,cidade\n\"Silva, Maria\",Canoas\n\n  ,  \nJoão,\n";

		List<LinhaCsv> linhas = ler(csv.getBytes(StandardCharsets.UTF_8));

		assertThat(linhas).extracting(LinhaCsv::numero).containsExactly(2, 5);
		assertThat(linhas.get(0).valor("nome")).isEqualTo("Silva, Maria");
		assertThat(linhas.get(1).valor("cidade")).isNull(); // célula vazia vira null
	}

	@Test
	void leArquivoWindows1252DoExcel() {
		byte[] conteudo = "nome;cidade\nJoão;São Paulo\n".getBytes(Charset.forName("windows-1252"));

		List<LinhaCsv> linhas = ler(conteudo);

		assertThat(linhas.get(0).valor("nome")).isEqualTo("João");
		assertThat(linhas.get(0).valor("cidade")).isEqualTo("São Paulo");
	}

	@Test
	void recusaColunaObrigatoriaFaltandoColunaDesconhecidaERepetida() {
		assertThatThrownBy(() -> ler("cidade\nCanoas\n".getBytes(StandardCharsets.UTF_8)))
				.isInstanceOf(NegocioException.class).hasMessageContaining("Faltam colunas obrigatórias no cabeçalho: nome");
		assertThatThrownBy(() -> ler("nome;idade\nAna;30\n".getBytes(StandardCharsets.UTF_8)))
				.hasMessageContaining("Coluna desconhecida no cabeçalho: \"idade\"");
		assertThatThrownBy(() -> ler("nome;Nome\nAna;Ana\n".getBytes(StandardCharsets.UTF_8)))
				.hasMessageContaining("aparece duas vezes");
	}

	@Test
	void recusaArquivoVazioOuSoComCabecalho() {
		assertThatThrownBy(() -> ler(new byte[0])).hasMessageContaining("vazio");
		assertThatThrownBy(() -> ler("nome;cidade\n".getBytes(StandardCharsets.UTF_8)))
				.hasMessageContaining("só o cabeçalho");
	}

	private static List<LinhaCsv> ler(byte[] conteudo) {
		return LeitorCsv.ler(conteudo, COLUNAS, OBRIGATORIAS);
	}

}
