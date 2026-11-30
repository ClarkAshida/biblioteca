package com.imd.ui;

import com.imd.enums.Permissao;
import com.imd.exception.BibliotecaException;
import com.imd.model.usuario.Usuario;
import com.imd.service.*;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.*;

public final class ConsoleCirculacao {
    private final Scanner entrada;
    private final PrintStream saida;
    private final EmprestimoMultaService service;
    private final AcervoService acervo;
    private final Usuario usuario;
    public ConsoleCirculacao(Scanner entrada,PrintStream saida,EmprestimoMultaService service,AcervoService acervo,Usuario usuario) {
        this.entrada=entrada;this.saida=saida;this.service=service;this.acervo=acervo;this.usuario=usuario;
    }
    private String ler(String campo) { saida.print(campo+": ");if(!entrada.hasNextLine()) throw new NoSuchElementException();return entrada.nextLine().strip(); }
    private long numero(String campo) { return Long.parseLong(ler(campo)); }
    private long leitor() { return usuario.temPermissao(Permissao.CONSULTAR_QUALQUER_EMPRESTIMO)?numero("ID do leitor"):usuario.getId(); }
    public void executar(boolean reservas) {
        while(true) {
            Tela.limpar(saida);
            if(reservas) saida.println("""
                    Reservas de materiais
                    1 - Solicitar reserva
                    2 - Consultar minhas reservas
                    3 - Consultar fila de espera
                    4 - Cancelar reserva
                    0 - Voltar""");
            else {
                saida.println("Empréstimos e multas\n1 - Emprestar material\n2 - Consultar empréstimos e multas\n3 - Renovar empréstimo\n4 - Encerrar acesso digital");
                if(usuario.temPermissao(Permissao.REGISTRAR_DEVOLUCAO)) saida.println("5 - Devolver livro físico");
                if(usuario.temPermissao(Permissao.REVOGAR_EBOOK)) saida.println("6 - Revogar acesso de e-book");
                if(usuario.temPermissao(Permissao.QUITAR_MULTA)) saida.println("7 - Quitar multa");
                saida.println("0 - Voltar");
            }
            try {
                String opcao=ler("Opção"); if(opcao.equals("0")) return;
                if(reservas) executarReserva(opcao); else executarEmprestimo(opcao);
            } catch(NoSuchElementException e) { return;
            } catch(BibliotecaException | IllegalArgumentException e) { saida.println(e.getMessage());
            } catch(SQLException e) { saida.println("Não foi possível concluir a operação no banco. Nenhuma alteração foi confirmada."); }
            Tela.pausar(entrada,saida);
        }
    }
    private void executarReserva(String opcao) throws SQLException {
        switch(opcao) {
            case "1" -> { var r=service.reservar(usuario,numero("ID do material"));saida.println("Reserva solicitada. ID: "+r.getId()); }
            case "2" -> {
                var reservas=service.consultarReservas(usuario);
                if(reservas.isEmpty()) saida.println("Nenhuma reserva encontrada.");
                for(var r:reservas) saida.printf("%d | %s | %s | Prazo: %s%n",r.getId(),acervo.buscar(r.getMaterialId()).getTitulo(),r.getStatus(),r.getPrazoRetirada());
            }
            case "3" -> {
                var fila=service.consultarFila(usuario,numero("ID do material"));
                if(fila.isEmpty()) saida.println("Fila vazia.");
                int posicao=0;
                for(var r:fila) saida.printf("Posição %d | %s | Prazo: %s%n",++posicao,r.getStatus(),r.getPrazoRetirada());
            }
            case "4" -> { service.cancelarReserva(usuario,numero("ID da reserva"));saida.println("Reserva cancelada."); }
            default -> saida.println("Opção inválida.");
        }
    }
    private void executarEmprestimo(String opcao) throws SQLException {
        switch(opcao) {
            case "1" -> { long leitor=leitor();long id=service.emprestar(usuario,leitor,numero("ID do material"));saida.println("Empréstimo realizado. ID: "+id); }
            case "2" -> {
                var emprestimos=service.consultar(usuario,leitor());
                if(emprestimos.isEmpty()) saida.println("Nenhum empréstimo encontrado.");
                for(var e:emprestimos) {
                    saida.printf("%d | %s | Prazo: %s | %s%n",e.getId(),e.getMaterial().getTitulo(),e.getDataPrevista(),e.getStatus());
                    for(var m:e.getMultas()) saida.printf("  Multa %d | R$ %.2f | %s%n",m.getId(),m.getValor(),m.getStatus());
                    if(e instanceof com.imd.model.emprestimo.EmprestimoFisico && e.getStatus()==com.imd.enums.StatusEmprestimo.ATIVO && e.calcularMulta()>0)
                        saida.printf("  Multa estimada até hoje: R$ %.2f (apurada na devolução)%n",e.calcularMulta());
                }
            }
            case "3" -> { service.renovar(usuario,numero("ID do empréstimo"));saida.println("Empréstimo renovado."); }
            case "4" -> { service.encerrarDigital(usuario,numero("ID do empréstimo"));saida.println("Acesso digital encerrado."); }
            case "5" -> { usuario.exigirPermissao(Permissao.REGISTRAR_DEVOLUCAO);service.devolver(usuario,numero("ID do empréstimo"));saida.println("Devolução registrada."); }
            case "6" -> { service.revogar(usuario,numero("ID do empréstimo"));saida.println("Acesso revogado."); }
            case "7" -> { service.quitarMulta(usuario,numero("ID da multa"));saida.println("Multa quitada."); }
            default -> saida.println("Opção inválida.");
        }
    }
}
