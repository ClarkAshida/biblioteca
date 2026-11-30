package com.imd.ui;

import com.imd.enums.Permissao;
import com.imd.enums.StatusSala;
import com.imd.exception.BibliotecaException;
import com.imd.model.sala.ReservaSala;
import com.imd.model.sala.SalaEstudo;
import com.imd.model.usuario.Usuario;
import com.imd.service.SalaService;

import java.io.PrintStream;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.stream.Stream;

public final class ConsoleSalas {
    private final Scanner entrada;
    private final PrintStream saida;
    private final SalaService service;
    private final Usuario usuario;

    public ConsoleSalas(Scanner entrada, PrintStream saida, SalaService service, Usuario usuario) {
        this.entrada = entrada;
        this.saida = saida;
        this.service = service;
        this.usuario = usuario;
    }

    private String ler(String campo) {
        saida.print(campo + ": ");
        if (!entrada.hasNextLine()) throw new NoSuchElementException();
        return entrada.nextLine().strip();
    }

    @FunctionalInterface
    private interface Acao {
        void executar() throws SQLException;
    }

    /** Opção do menu. Permissão nula significa que todo leitor logado vê a opção. */
    private record Opcao(String titulo, Permissao permissao, Acao acao) {}

    /** Só as opções permitidas, na ordem de exibição: o número mostrado é a posição na lista. */
    private List<Opcao> opcoesDoUsuario() {
        return Stream.of(
            new Opcao("Cadastrar sala", Permissao.GERENCIAR_SALAS, () -> {
                long id = service.cadastrar(ler("Identificação"), Integer.parseInt(ler("Capacidade")), Integer.parseInt(ler("Tempo máximo em minutos")));
                saida.println("Sala cadastrada. ID: " + id);
            }),
            new Opcao("Listar salas", null, this::listar),
            new Opcao("Consultar sala por ID", null, this::consultar),
            new Opcao("Atualizar sala", Permissao.GERENCIAR_SALAS, this::atualizar),
            new Opcao("Excluir sala", Permissao.GERENCIAR_SALAS, () -> {
                service.excluir(Long.parseLong(ler("ID da sala")));
                saida.println("Sala excluída.");
            }),
            new Opcao("Gerenciar equipamentos", Permissao.GERENCIAR_SALAS, this::equipamentos),
            new Opcao("Gerenciar horários", Permissao.GERENCIAR_SALAS, this::horarios),
            new Opcao("Criar reserva", Permissao.RESERVAR_SALA, this::criarReserva),
            new Opcao("Consultar reservas", null, this::consultarReservas),
            new Opcao("Realizar check-in", Permissao.CHECK_IN, () -> {
                service.checkIn(Long.parseLong(ler("ID da reserva")), usuario.getId(), null);
                saida.println("Check-in realizado.");
            }),
            new Opcao("Realizar check-out", Permissao.CHECK_OUT, () -> {
                service.checkOut(Long.parseLong(ler("ID da reserva")), usuario.getId(), null);
                saida.println("Check-out realizado.");
            }),
            new Opcao("Cancelar reserva", Permissao.CANCELAR_RESERVA_SALA, () -> {
                service.cancelarReserva(Long.parseLong(ler("ID da reserva")), usuario.getId());
                saida.println("Reserva cancelada.");
            }),
            new Opcao("Consultar disponibilidade", null, this::disponibilidade)
        ).filter(o -> o.permissao() == null || usuario.temPermissao(o.permissao())).toList();
    }

    public void executar() {
        while (true) {
            var opcoes = opcoesDoUsuario();
            Tela.limpar(saida);
            saida.println("Salas de estudo");
            for (int i = 0; i < opcoes.size(); i++) saida.println((i + 1) + " - " + opcoes.get(i).titulo());
            saida.println("0 - Voltar ao menu principal");

            try {
                String texto = ler("Opção");
                if (texto.equals("0")) return;
                int posicao = Integer.parseInt(texto);
                if (posicao < 1 || posicao > opcoes.size()) {
                    saida.println("Opção inválida.");
                } else {
                    var opcao = opcoes.get(posicao - 1);
                    if (opcao.permissao() != null) usuario.exigirPermissao(opcao.permissao());
                    opcao.acao().executar();
                }
            } catch (NoSuchElementException e) { return; }
            catch (NumberFormatException e) { saida.println("Entrada numérica inválida."); }
            catch (java.time.format.DateTimeParseException e) { saida.println("Data ou horário inválido. Use AAAA-MM-DD e HH:mm."); }
            catch (BibliotecaException e) { saida.println(e.getMessage()); }
            catch (IllegalArgumentException e) { saida.println("Entrada inválida: " + e.getMessage()); }
            catch (SQLException e) { saida.println("Operação recusada pelo banco: " + e.getMessage()); }
            Tela.pausar(entrada, saida);
        }
    }

    private void listar() throws SQLException {
        var salas = service.listar();
        if (salas.isEmpty()) saida.println("Nenhuma sala cadastrada.");
        for (var sala : salas) saida.printf("%d | %s | %d lugares | %d min | %s%n", sala.getId(), sala.getIdentificacao(), sala.getCapacidade(), sala.getTempoMaximoPermanencia(), sala.consultarStatus());
    }

    private void consultar() throws SQLException {
        var sala = service.consultar(Long.parseLong(ler("ID da sala")));
        imprimirSala(sala);
    }

    private void imprimirSala(SalaEstudo sala) {
        saida.printf("%d | %s | %d lugares | %d min | %s%n", sala.getId(), sala.getIdentificacao(), sala.getCapacidade(), sala.getTempoMaximoPermanencia(), sala.consultarStatus());
        for (var equipamento : sala.getEquipamentos()) saida.printf("  Equipamento: %s (%s)%n", equipamento.getNome(), equipamento.isDisponivel() ? "disponível" : "indisponível");
        for (var horario : sala.getHorarios()) saida.printf("  Horário: %s - %s%n", horario.getInicio(), horario.getFim());
    }

    private void atualizar() throws SQLException {
        long id = Long.parseLong(ler("ID da sala"));
        var sala = service.consultar(id);
        saida.println("Pressione Enter para manter os valores entre colchetes.");
        String identificacao = ler("Nova identificação [" + sala.getIdentificacao() + "]");
        if (identificacao.isEmpty()) identificacao = sala.getIdentificacao();
        int capacidade = lerInteiroOuAtual("Nova capacidade", sala.getCapacidade());
        int tempoMaximo = lerInteiroOuAtual("Novo tempo máximo em minutos", sala.getTempoMaximoPermanencia());
        service.atualizar(id, identificacao, capacidade, tempoMaximo, sala.getStatus());
        saida.println("Sala atualizada.");
    }

    private int lerInteiroOuAtual(String campo, int atual) {
        String valor = ler(campo + " [" + atual + "]");
        return valor.isEmpty() ? atual : Integer.parseInt(valor);
    }

    private void equipamentos() throws SQLException {
        saida.println("1 - Cadastrar; 2 - Atualizar; 3 - Remover; 4 - Consultar");
        String opcao = ler("Opção");
        long salaId = Long.parseLong(ler("ID da sala"));
        if (opcao.equals("4")) { imprimirSala(service.consultar(salaId)); return; }
        String nome = ler("Nome do equipamento");
        if (opcao.equals("1") || opcao.equals("2")) {
            boolean disponivel = ler("Disponível? (sim/não)").equalsIgnoreCase("sim");
            if (opcao.equals("1")) service.cadastrarEquipamento(salaId, nome, disponivel); else service.atualizarEquipamento(salaId, nome, disponivel);
            saida.println("Equipamento atualizado.");
        } else if (opcao.equals("3")) { service.removerEquipamento(salaId, nome); saida.println("Equipamento removido."); }
        else saida.println("Opção inválida.");
    }

    private void horarios() throws SQLException {
        saida.println("1 - Cadastrar; 2 - Atualizar; 3 - Remover; 4 - Consultar");
        String opcao = ler("Opção");
        if (!Arrays.asList("1", "2", "3", "4").contains(opcao)) {
            saida.println("Opção inválida.");
            return;
        }
        long salaId = Long.parseLong(ler("ID da sala"));
        switch (opcao) {
            case "1" -> {
                LocalTime inicio = LocalTime.parse(ler("Horário inicial (HH:mm)"));
                LocalTime fim = LocalTime.parse(ler("Horário final (HH:mm)"));
                service.cadastrarHorario(salaId, inicio, fim);
                saida.println("Horário cadastrado.");
            }
            case "2" -> {
                LocalTime inicioAntigo = LocalTime.parse(ler("Horário inicial antigo (HH:mm)"));
                LocalTime fimAntigo = LocalTime.parse(ler("Horário final antigo (HH:mm)"));
                LocalTime inicioNovo = LocalTime.parse(ler("Novo horário inicial (HH:mm)"));
                LocalTime fimNovo = LocalTime.parse(ler("Novo horário final (HH:mm)"));
                service.atualizarHorario(salaId, inicioAntigo, fimAntigo, inicioNovo, fimNovo);
                saida.println("Horário atualizado.");
            }
            case "3" -> {
                LocalTime inicio = LocalTime.parse(ler("Horário inicial (HH:mm)"));
                LocalTime fim = LocalTime.parse(ler("Horário final (HH:mm)"));
                service.removerHorario(salaId, inicio, fim);
                saida.println("Horário removido.");
            }
            case "4" -> imprimirSala(service.consultar(salaId));
        }
    }

    private void criarReserva() throws SQLException {
        long salaId = Long.parseLong(ler("ID da sala"));
        LocalDate data = LocalDate.parse(ler("Data (AAAA-MM-DD)"));
        LocalTime inicio = LocalTime.parse(ler("Horário inicial (HH:mm)"));
        LocalTime fim = LocalTime.parse(ler("Horário final (HH:mm)"));
        long id = service.criarReserva(usuario.getId(), salaId, data, inicio, fim);
        saida.println("Reserva criada. ID: " + id);
    }

    private void consultarReservas() throws SQLException {
        // Quem não gerencia salas só enxerga as próprias reservas.
        if (!usuario.temPermissao(Permissao.GERENCIAR_SALAS)) {
            imprimirReservas(service.listarReservasPorUsuario(usuario.getId()));
            return;
        }
        saida.println("1 - Todas; 2 - Por usuário; 3 - Por sala; 4 - Por período");
        String opcao = ler("Opção");
        List<ReservaSala> reservas;
        switch (opcao) {
            case "2" -> reservas = service.listarReservasPorUsuario(Long.parseLong(ler("ID do usuário")));
            case "3" -> reservas = service.listarReservasPorSala(Long.parseLong(ler("ID da sala")));
            case "4" -> reservas = service.listarReservasPorPeriodo(LocalDate.parse(ler("Data inicial")), LocalDate.parse(ler("Data final")));
            default -> reservas = service.listarReservas();
        }
        imprimirReservas(reservas);
    }

    private void imprimirReservas(List<ReservaSala> reservas) {
        if (reservas.isEmpty()) saida.println("Nenhuma reserva encontrada.");
        for (var reserva : reservas) saida.printf("%d | Sala %d | Usuário %d | %s %s-%s | %s%n", reserva.getId(), reserva.getSala().getId(), reserva.getLeitor().getId(), reserva.getData(), reserva.getHorario().getInicio(), reserva.getHorario().getFim(), reserva.getStatus());
    }

    private void disponibilidade() throws SQLException {
        long salaId = Long.parseLong(ler("ID da sala"));
        LocalDate data = LocalDate.parse(ler("Data (AAAA-MM-DD)"));
        LocalTime inicio = LocalTime.parse(ler("Horário inicial (HH:mm)"));
        LocalTime fim = LocalTime.parse(ler("Horário final (HH:mm)"));
        saida.println(service.verificarDisponibilidade(salaId, data, inicio, fim) ? "Sala disponível no intervalo." : "Sala indisponível no intervalo.");
    }
}
