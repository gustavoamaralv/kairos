package br.com.kairos.service;

import br.com.kairos.model.Tarefa;

import java.util.ArrayList;

public class GerenciadorTarefas {
    private ArrayList <Tarefa> tarefas = new ArrayList<>();

    public GerenciadorTarefas () {

    }

    public void adicionarTarefa(Tarefa tarefa) {
        tarefas.add(tarefa);
    }

    public int quantidadeTarefas() {
        return tarefas.size();
    }

    public void listarTarefas () {
        for (Tarefa tarefa : tarefas) {
            System.out.println("Nome: " + tarefa.getNome());
            System.out.println("Estado: " + tarefa.isConcluida());
            System.out.println();
        }
    }

}