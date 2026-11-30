package com.imd.ui;

import java.io.PrintStream;
import java.util.Scanner;


public final class Tela {
    private Tela() {}

    public static void mostrarAbertura(PrintStream saida) {
        saida.println("""
                      ___...--~~~~~-._   _.-~~~~~--...___
                    //               `V'               \\\\
                   //   BIBLIOTECA    |       CLI       \\\\
                  //__...--~~~~~~-._  |  _.-~~~~~~--...__\\\\
                 //__.....----~~~~._\\ | /_.~~~~----.....__\\\\
                ====================\\\\|//====================
                          BEM-VINDO A BIBLIOTECA CLI
                """);
    }

    public static void limpar(PrintStream saida) {
        saida.print("\033[H\033[2J");
        saida.flush();
    }

    public static void pausar(Scanner entrada, PrintStream saida) {
        saida.print("\nPressione ENTER para continuar...");
        saida.flush();
        if (entrada.hasNextLine()) entrada.nextLine();
    }
}
