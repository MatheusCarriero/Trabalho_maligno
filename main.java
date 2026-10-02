import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.Scanner;

public class Main {

    public static void main(String[] args)
        throws InterruptedException {

        Scanner scanner = new Scanner(System.in);

        System.out.print("Quantidade de elementos: ");
        int quantidade = scanner.nextInt();

        byte[] vetor = new byte[quantidade];

        System.out.println("1 - Digitar");
        System.out.println("2 - Aleatorio");
        int opcao = scanner.nextInt();

        if (opcao == 1) {

            for (int i = 0; i < quantidade; i++)
                vetor[i] = scanner.nextByte();

        } else {

            Random random = new Random();

            for (int i = 0; i < quantidade; i++)
                vetor[i] =
                    (byte) (random.nextInt(256) - 128);
        }

        int processadores =
            Runtime.getRuntime().availableProcessors();

        int quantidadeThreads =
            Math.max(1, processadores - 1);

        int tamanhoParte =
            (int) Math.ceil(
                (double) quantidade / quantidadeThreads
            );

        ArrayList<ThreadOrdenadora> threads =
            new ArrayList<>();

        for (int i = 0; i < quantidadeThreads; i++) {

            int inicio = i * tamanhoParte;

            if (inicio >= quantidade)
                break;

            int fim =
                Math.min(inicio + tamanhoParte, quantidade);

            byte[] parte =
                Arrays.copyOfRange(vetor, inicio, fim);

            ThreadOrdenadora thread =
                new ThreadOrdenadora(parte);

            threads.add(thread);
            thread.start();
        }

        ArrayList<byte[]> partesOrdenadas =
            new ArrayList<>();

        for (ThreadOrdenadora thread : threads) {
            thread.join();
            partesOrdenadas.add(thread.getResultado());
        }

        // Proximo passo:
        // juntar os pedaços usando ThreadMisturadora

        scanner.close();
    }
}