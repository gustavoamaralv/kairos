package br.com.kairos;

import java.util.Scanner;

import br.com.kairos.model.Tarefa;
import br.com.kairos.service.GerenciadorTarefas;

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        GerenciadorTarefas gerenciador = new GerenciadorTarefas();

        System.out.println("Bem-vindo ao KAIROS!");
        System.out.println("Faça o tempo ter propósito.");
        System.out.println();

        int escolhaUsuario;

        do {
            exibirMenu();

            escolhaUsuario = sc.nextInt();
            sc.nextLine();

            switch (escolhaUsuario) {
                case 1:
                    System.out.println("--- Cadastro de tarefa ---");

                    System.out.println();

                    System.out.print("Digite o nome da tarefa: ");
                    String nomeTarefa = sc.nextLine();

                    System.out.print("Digite o horário: ");
                    String horarioTarefa = sc.nextLine();

                    System.out.print("Digite a duração em minutos: ");
                    int duracaoEmMinutos = sc.nextInt();

                    Tarefa tarefa = new Tarefa(nomeTarefa, horarioTarefa, duracaoEmMinutos, false);

                    gerenciador.adicionarTarefa(tarefa);

                    System.out.println("Tarefa cadastrada com sucesso!");

                    break;
                case 2:
                    gerenciador.listarTarefas();
                    break;
                case 3:
                    System.out.println("Total de tarefas cadastradas: "
                            + gerenciador.quantidadeTarefas());
                    break;
                case 0:
                    System.out.println("Encerrando o KAIROS...");
                    break;
                default:
                    System.out.println("Opção inválida");
                    break;
            }

            System.out.println();

        } while (escolhaUsuario != 0);

        sc.close();

    }

    public static void exibirMenu() {
        System.out.println("========== KAIROS ==========");
        System.out.println();
        System.out.println("1 - Cadastrar tarefa");
        System.out.println("2 - Listar tarefas");
        System.out.println("3 - Quantidade de tarefas");
        System.out.println("0 - Sair");

        System.out.println();

        System.out.print("Escolha uma opção: ");
    }

}