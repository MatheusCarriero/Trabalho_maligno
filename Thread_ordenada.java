import java.util.Arrays;

public class ThreadOrdenadora extends Thread {

    private byte[] vetor;
    private byte[] resultado;

    public ThreadOrdenadora(byte[] vetor) {
        this.vetor = vetor;
    }

    public void run() {
        resultado = mergeSort(vetor);
    }

    public byte[] getResultado() {
        return resultado;
    }

    private byte[] mergeSort(byte[] vetor) {

        if (vetor.length <= 1)
            return vetor;

        int meio = vetor.length / 2;

        byte[] esquerda = mergeSort(
            Arrays.copyOfRange(vetor, 0, meio)
        );

        byte[] direita = mergeSort(
            Arrays.copyOfRange(vetor, meio, vetor.length)
        );

        return juntar(esquerda, direita);
    }

    private byte[] juntar(byte[] esquerda, byte[] direita) {

        byte[] resultado =
            new byte[esquerda.length + direita.length];

        int i = 0, j = 0, k = 0;

        while (i < esquerda.length && j < direita.length) {
            if (esquerda[i] <= direita[j])
                resultado[k++] = esquerda[i++];
            else
                resultado[k++] = direita[j++];
        }

        while (i < esquerda.length)
            resultado[k++] = esquerda[i++];

        while (j < direita.length)
            resultado[k++] = direita[j++];

        return resultado;
    }
}