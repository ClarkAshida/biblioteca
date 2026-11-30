package com.imd.infraestrutura.banco;

import com.imd.infraestrutura.seguranca.GeradorHash;
import java.sql.SQLException;
import java.time.LocalTime;

/** Exemplos para demonstração. Executa uma vez por banco, sem sobrescrever cadastros existentes. */
public final class CargaInicial {
    private static final String VERSAO = "exemplos-v1";
    private final Banco banco;

    public CargaInicial(FabricaConexoes fabrica) { banco = new Banco(fabrica); }

    public boolean carregar() throws SQLException {
        return banco.transacao(() -> {
            if (banco.contar("SELECT COUNT(*) FROM cargas_iniciais WHERE nome=?", VERSAO) > 0) return false;

            usuario("BIBLIOTECARIO", "Administrador", "admin@biblioteca.com", "admin123", "0001", null);
            usuario("ALUNO", "Flávio", "flavio@gmail.com", "flavio123", "20260001", "Tecnologia da Informação");
            usuario("ALUNO", "Ana Silva", "ana@biblioteca.com", "aluno123", "20260002", "Engenharia de Software");
            usuario("PROFESSOR", "Carlos Souza", "carlos@biblioteca.com", "professor123", "PROF001", "Instituto Metrópole Digital");
            usuario("BIBLIOTECARIO", "Marina Costa", "marina@biblioteca.com", "biblio123", "BIB001", null);

            livro("Dom Casmurro", "Machado de Assis", "9788535914849", "DC", 3);
            livro("O Cortiço", "Aluísio Azevedo", "9788525406958", "OC", 2);
            livro("Clean Code", "Robert C. Martin", "9780132350884", "CC", 2);
            livro("Effective Java", "Joshua Bloch", "9780134685991", "EJ", 1);
            livro("O Pequeno Príncipe", "Antoine de Saint-Exupéry", "9788522031447", "PP", 2);

            ebook("Algoritmos: Teoria e Prática", "Thomas H. Cormen e outros", "9788595158092", 3);
            ebook("Design Patterns", "Erich Gamma e outros", "9780201633610", 2);
            ebook("A Metamorfose", "Franz Kafka", "9788535914848", 1);

            sala("Sala 01 — Estudo individual", 2, 60, "Computador");
            sala("Sala 02 — Trabalho em grupo", 6, 120, "Projetor");
            sala("Sala 03 — Reuniões", 10, 180, "Televisão");

            banco.atualizar("INSERT INTO cargas_iniciais(nome) VALUES (?)", VERSAO);
            return true;
        });
    }

    private void usuario(String tipo, String nome, String email, String senha, String matricula, String complemento) throws SQLException {
        if (banco.contar("SELECT COUNT(*) FROM usuarios WHERE email=? OR matricula=?", email, matricula) > 0) return;
        banco.inserir("INSERT INTO usuarios(tipo,nome,email,senha_hash,perfis,matricula,curso,departamento) VALUES (?,?,?,?,?,?,?,?)",
                tipo, nome, email, GeradorHash.gerar(senha),
                tipo.equals("BIBLIOTECARIO") ? "LEITOR,BIBLIOTECARIO" : "LEITOR", matricula,
                tipo.equals("ALUNO") ? complemento : null, tipo.equals("PROFESSOR") ? complemento : null);
    }

    private void livro(String titulo, String autor, String isbn, String prefixo, int quantidade) throws SQLException {
        if (banco.contar("SELECT COUNT(*) FROM materiais WHERE tipo='FISICO' AND isbn=?", isbn) > 0) return;
        // Se um código já pertence a um cadastro da equipe, preserva o cadastro e ignora este exemplo.
        for (int i = 1; i <= quantidade; i++) {
            if (banco.contar("SELECT COUNT(*) FROM exemplares WHERE codigo=?", codigo(prefixo, i)) > 0) return;
        }
        long id = banco.inserir("INSERT INTO materiais(tipo,titulo,autor,isbn) VALUES ('FISICO',?,?,?)", titulo, autor, isbn);
        for (int i = 1; i <= quantidade; i++) banco.atualizar("INSERT INTO exemplares(codigo,livro_id) VALUES (?,?)", codigo(prefixo, i), id);
    }

    private String codigo(String prefixo, int numero) { return "EX-" + prefixo + "-" + numero; }

    private void ebook(String titulo, String autor, String isbn, int licencas) throws SQLException {
        if (banco.contar("SELECT COUNT(*) FROM materiais WHERE tipo='EBOOK' AND isbn=?", isbn) > 0) return;
        banco.inserir("INSERT INTO materiais(tipo,titulo,autor,isbn,licencas_totais,licencas_em_uso) VALUES ('EBOOK',?,?,?,?,0)", titulo, autor, isbn, licencas);
    }

    private void sala(String identificacao, int capacidade, int permanencia, String equipamento) throws SQLException {
        if (banco.contar("SELECT COUNT(*) FROM salas_estudo WHERE identificacao=?", identificacao) > 0) return;
        long id = banco.inserir("INSERT INTO salas_estudo(identificacao,capacidade,tempo_maximo_permanencia) VALUES (?,?,?)", identificacao, capacidade, permanencia);
        banco.atualizar("INSERT INTO equipamentos(sala_id,nome,disponivel) VALUES (?,?,TRUE)", id, equipamento);
        banco.atualizar("INSERT INTO equipamentos(sala_id,nome,disponivel) VALUES (?, 'Quadro branco',TRUE)", id);
        banco.atualizar("INSERT INTO horarios_sala(sala_id,inicio,fim) VALUES (?,?,?)", id, LocalTime.of(8,0), LocalTime.of(18,0));
    }
}
