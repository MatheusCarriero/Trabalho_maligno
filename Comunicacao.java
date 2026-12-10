import java.io.Serializable;

// Mensagens enviadas entre o cliente e o servidor.
public abstract class Comunicacao implements Serializable {
    private static final long serialVersionUID = 1L;
    private final byte[] vetor;

    public Comunicacao(byte[] vetor) {
        this.vetor = vetor;
    }

    public byte[] getVetor() {
        return vetor;
    }
}

class PedidoCapacidade extends Comunicacao {
    private static final long serialVersionUID = 1L;
    public PedidoCapacidade() {
        super(null);
    }
}

class RespostaCapacidade extends Comunicacao {
    private static final long serialVersionUID = 1L;
    private final int processadores;

    public RespostaCapacidade(int processadores) {
        super(null);
        this.processadores = processadores;
    }

    public int getProcessadores() {
        return processadores;
    }
}

class PedidoOrdenacao extends Comunicacao {
    private static final long serialVersionUID = 1L;
    public PedidoOrdenacao(byte[] vetor) {
        super(vetor);
    }
}

class OrdenacaoPronta extends Comunicacao {
    private static final long serialVersionUID = 1L;
    public OrdenacaoPronta(byte[] vetor) {
        super(vetor);
    }
}

class PedidoMerge extends Comunicacao {
    private static final long serialVersionUID = 1L;
    private final byte[] segundoVetor;

    public PedidoMerge(byte[] vetor1, byte[] vetor2) {
        super(vetor1);
        this.segundoVetor = vetor2;
    }

    public byte[] getSegundoVetor() {
        return segundoVetor;
    }
}

class MergePronto extends Comunicacao {
    private static final long serialVersionUID = 1L;
    public MergePronto(byte[] vetor) {
        super(vetor);
    }
}

class EncerrarUso extends Comunicacao {
    private static final long serialVersionUID = 1L;
    public EncerrarUso() {
        super(null);
    }
}

class ErroOperacao extends Comunicacao {
    private static final long serialVersionUID = 1L;
    private final String mensagem;

    public ErroOperacao(String mensagem) {
        super(null);
        this.mensagem = mensagem;
    }

    public String getMensagem() {
        return mensagem;
    }
}
