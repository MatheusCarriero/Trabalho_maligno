public class ThreadMisturadora extends Thread {

    private byte[] vetor1;
    private byte[] vetor2;
    private byte[] resultado;

    public ThreadMisturadora(byte[] vetor1, byte[] vetor2) {
        this.vetor1 = vetor1;
        this.vetor2 = vetor2;
    }

    public void run() {

        resultado =
            new byte[vetor1.length + vetor2.length];

        int i = 0, j = 0, k = 0;

        while (i < vetor1.length && j < vetor2.length) {
            if (vetor1[i] <= vetor2[j])
                resultado[k++] = vetor1[i++];
            else
                resultado[k++] = vetor2[j++];
        }

        while (i < vetor1.length)
            resultado[k++] = vetor1[i++];

        while (j < vetor2.length)
            resultado[k++] = vetor2[j++];
    }

    public byte[] getResultado() {
        return resultado;
    }
}