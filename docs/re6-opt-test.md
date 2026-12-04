# RE6 Opt Test

Experimental Android ARM64 build, separate package `io.github.jacksonjk.re6opttest`.

The ADPF change reduces thread membership scans to four per second while keeping per-frame CPU sampling, and retries refused session creation with bounded backoff. The `build` workflow produces `re6-opt-test.apk` and a SHA-256 checksum; the APK is debug-key signed in Release mode. Lua support is disabled in this experimental build. No game assets are included.

Test the same scene and settings against the original APK, after warming shader caches. Compare frame pacing, FPS, RAM and temperature. Back up saves and use a separate writable data directory when comparing installs. Graphics settings are unchanged by the native patch. If using Mali, test the existing ASTC texture option and empty-barrier optimization separately; revert any option causing visual artifacts or instability. No device benchmark has been performed.

## Português (Brasil)

O launcher seleciona português automaticamente em dispositivos com idioma pt, ou pelo seletor de idiomas. Inglês e chinês permanecem disponíveis. A tradução é parcial e não altera textos, áudio ou arquivos do jogo. O fundo original é desenhado pelo Android e utiliza fontes do sistema.

## Tela e texturas

A primeira inicialização em uma pasta nova seleciona 2608 × 1200 e ajuste à tela. Resoluções escolhidas anteriormente são preservadas. O aplicativo solicita um modo físico de 2608 × 1200 se o aparelho anunciar suporte; outros aparelhos mantêm seu modo físico. O modo de renderização de alta resolução aumenta substancialmente o custo de GPU, podendo ser reduzido em Gráficos.

O perfil experimental de cintilação desativa atalhos de texturas e barreiras, mantém testes alfa, depth bias e divisão de overlays, e habilita verificações de texturas mais frequentes e desativa memo de descritores. Em Configurações > Sistema > Desempenho, há também um perfil mais conservador para renderização em blocos, desativando otimizações de render pass. Teste na mesma cena e com o mesmo driver, primeiro com o perfil básico. A correção não foi validada em hardware e pode reduzir FPS. Se persistir, envie log.txt, nome da GPU e versão do driver. Não apague saves nem caches automaticamente.

## Revisão de compatibilidade Adreno 840

- O modo original/suave de filtragem de sombras substitui o antigo padrão experimental de pontos uma vez. A opção de pontos continua disponível para comparação.
- No driver proprietário da Adreno 840, Auto para arrays de texturas usa o caminho bindless se a GPU anunciar suporte à indexação não uniforme de imagens. A opção Desligado restaura o caminho antigo. A troca exige reiniciar e não foi validada no aparelho.
- O log detalhado e o log por segundo de draws ignorados ficam desligados após a migração; o resumo de sombras a cada cinco segundos permanece disponível. Não são apagados caches, saves, drivers importados ou arquivos do jogo.
- A engrenagem abre diretamente em Gráficos; as opções de compatibilidade e captura estão em Gráficos avançados. O tema padrão RE6 Carmesim substitui o azul, mantendo as outras opções de tema. O menu não usa presets.
- Teste primeiro o driver do sistema, com filtragem Original / suave e arrays em Automático. Se houver falhas de compilação ou tela preta, teste arrays Desligado e envie o relatório. Compare a mesma cena com as mesmas configurações, sem log detalhado.
