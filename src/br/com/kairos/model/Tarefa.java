package br.com.kairos.model;

public class Tarefa {
    private String nome;
    private String horario;
    private int duracaoMinutos;
    private boolean concluida;

    public Tarefa (String nome, String horario, int duracaoMinutos, boolean concluido) {
        this.nome = nome;
        this.horario = horario;
        this.duracaoMinutos = duracaoMinutos;
        this.concluida = concluido;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getHorario() {
        return horario;
    }

    public void setHorario(String horario) {
        this.horario = horario;
    }

    public int getDuracaoMinutos() {
        return duracaoMinutos;
    }

    public void setDuracaoMinutos(int duracaoMinutos) {
        this.duracaoMinutos = duracaoMinutos;
    }

    public boolean isConcluida() {
        return concluida;
    }

    public void concluir() {
        this.concluida = true;
    }

    public void reabrir() {
        this.concluida = false;
    }

}
