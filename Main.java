import java.util.ArrayList;
import java.util.Arrays;
import java.util.InputMismatchException;
import java.util.Random;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        try {
            System.out.print("Quantidade de elementos: ");
            int quantidade = scanner.nextInt();

            if (quantidade <= 0) {
                System.out.println("Quantidade invalida.");
                return;
            }

            byte[] vetor = new byte[quantidade];

            System.out.println("1 - Digitar");
            System.out.println("2 - Aleatorio");
            int opcao = scanner.nextInt();

            if (opcao == 1) {
                for (int i = 0; i < quantidade; i++) {
                    System.out.print("Elemento " + i + ": ");
                    vetor[i] = scanner.nextByte();
                }
            } else if (opcao == 2) {
                Random random = new Random();
                for (int i = 0; i < quantidade; i++)
                    vetor[i] = (byte) (random.nextInt(256) - 128);
            } else {
                System.out.println("Opcao invalida.");
                return;
            }

            int processadores = Runtime.getRuntime().availableProcessors();
            int quantidadeThreads = Math.max(1, processadores - 1);

            System.out.println("[LOG] Processadores: " + processadores);
            System.out.println("[LOG] Threads ordenadoras: " + quantidadeThreads);
            System.out.println("[LOG] Iniciando ordenacao paralela...");

            long inicio = System.nanoTime();
            byte[] ordenado = ordenarComThreads(vetor, quantidadeThreads);
            double tempoParalelo = (System.nanoTime() - inicio) / 1_000_000_000.0;

            System.out.println("[LOG] Ordenacao paralela finalizada.");
            System.out.println("[LOG] Iniciando ordenacao sem paralelismo...");

            inicio = System.nanoTime();
            byte[] sequencial = ThreadOrdenadora.mergeSort(vetor.clone());
            double tempoSequencial = (System.nanoTime() - inicio) / 1_000_000_000.0;

            System.out.println("[LOG] Ordenacao sem paralelismo finalizada.");

            if (!Arrays.equals(ordenado, sequencial)) {
                System.out.println("Erro: resultados diferentes.");
                return;
            }

            int menu;
            do {
                System.out.println("\n1 - Imprimir vetor inteiro");
                System.out.println("2 - Imprimir parte do vetor");
                System.out.println("3 - Mostrar tempos");
                System.out.println("0 - Sair");
                menu = scanner.nextInt();

                if (menu == 1) {
                    System.out.println(Arrays.toString(ordenado));
                } else if (menu == 2) {
                    System.out.print("Inicio: ");
                    int primeiro = scanner.nextInt();
                    System.out.print("Fim: ");
                    int ultimo = scanner.nextInt();

                    if (primeiro >= 0 && ultimo < ordenado.length && primeiro <= ultimo)
                        System.out.println(Arrays.toString(
                            Arrays.copyOfRange(ordenado, primeiro, ultimo + 1)
                        ));
                    else
                        System.out.println("Intervalo invalido.");
                } else if (menu == 3) {
                    System.out.printf("Com threads: %.6f s%n", tempoParalelo);
                    System.out.printf("Sem threads: %.6f s%n", tempoSequencial);
                } else if (menu != 0) {
                    System.out.println("Opcao invalida.");
                }

            } while (menu != 0);

        } catch (InputMismatchException erro) {
            System.out.println("Entrada invalida.");
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            System.out.println("Execucao interrompida.");
        } catch (OutOfMemoryError erro) {
            System.out.println("Memoria insuficiente.");
        } finally {
            scanner.close();
        }
    }

    private static byte[] ordenarComThreads(byte[] vetor, int quantidadeThreads)
        throws InterruptedException {

        ArrayList<ThreadOrdenadora> threads = new ArrayList<>();
        ArrayList<byte[]> partesOrdenadas = new ArrayList<>();

        for (int i = 0; i < quantidadeThreads; i++) {
            int inicio = i * vetor.length / quantidadeThreads;
            int fim = (i + 1) * vetor.length / quantidadeThreads;

            ThreadOrdenadora thread = new ThreadOrdenadora(
                Arrays.copyOfRange(vetor, inicio, fim)
            );

            threads.add(thread);
            thread.start();
        }

        for (ThreadOrdenadora thread : threads) {
            thread.join();
            partesOrdenadas.add(thread.getResultado());
        }

        int rodada = 1;

        while (partesOrdenadas.size() > 1) {
            System.out.println("[LOG] Rodada de merge " + rodada++);

            ArrayList<ThreadMisturadora> misturadoras = new ArrayList<>();
            ArrayList<byte[]> novasPartes = new ArrayList<>();

            for (int i = 0; i + 1 < partesOrdenadas.size(); i += 2) {
                ThreadMisturadora thread = new ThreadMisturadora(
                    partesOrdenadas.get(i), partesOrdenadas.get(i + 1)
                );

                misturadoras.add(thread);
                thread.start();
            }

            for (ThreadMisturadora thread : misturadoras) {
                thread.join();
                novasPartes.add(thread.getResultado());
            }

            if (partesOrdenadas.size() % 2 != 0)
                novasPartes.add(partesOrdenadas.get(partesOrdenadas.size() - 1));

            partesOrdenadas = novasPartes;
        }

        return partesOrdenadas.get(0);
    }
}
