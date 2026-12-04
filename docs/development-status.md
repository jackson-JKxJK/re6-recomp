# NEXUS — Estado do desenvolvimento
Atualizado em 2026-12-04. Branch experimental re6-opt-test.

## Referência verificável
- SHA 81d151c71cd415d4625cb23b7bdff6818853ce7b, run 47305548185: sucesso; workflow compila APK Release arm64, verifica assinatura e gera SHA-256. Artifact 15826103060, re6-opt-test, 5.923.795 bytes, não expirado na consulta.
- Não há confirmação de execução desta revisão em hardware. A última comparação visual fornecida pelo proprietário precede esta revisão.

## Registro de bugs
| ID | Prioridade | Sintoma/evidência | Estado |
|---|---|---|---|
| RE6-001 | P0 | POCO F8 Ultra/Adreno 840: grandes polígonos pretos intermitentes na introdução, driver original. Capturas 23–24 FPS. | Aberto; causa não comprovada |
| RE6-002 | P1 | Turnip 27.0.0 R3: blocos escuros pequenos no braço; capturas 61–74 FPS. | Aberto; hipótese de filtragem por pontos |
| RE6-003 | P1 | Desempenho diferente entre drivers; aviso DEBUG ON SLOW presente nas capturas. | Sem benchmark controlado |
| RE6-004 | P2 | Menu gráfico antes enterrado, opções técnicas duplicadas. | Redesign compilado; validação de interface pendente |

## Hipóteses e revisão
- A mudança visual entre drivers aumenta a suspeita de interação com driver/pipeline, mas não prova causa única. Distinguir malha deformada, iluminação, bordas de sombra e cintilação temporal.
- As tentativas anteriores (filtragem conservadora, aspecto depth, replay de estados, comparação gather, validação estrita de geometria) não foram isoladas em ensaios controlados. Não marcá-las como confirmadas.
- A revisão 81d151c restaura o filtro do jogo e usa bindless condicional no driver proprietário A840. O suporte anunciado não garante que compilação e amostragem estejam corretas. Testar Auto versus Off. A alternativa gather é aproximação em nível base e deve ser comparada separadamente.
- A geometria estrita e barreiras conservadoras podem custar CPU/GPU. Não reduzir qualidade ou forçar novas opções sem evidência.
- Auditoria de código: docs/architecture.md, docs/gpus-and-drivers.md, executor.cpp, program.cpp, SettingsMenu.java, workflow build.yml. Testes Android existentes incluem vertex_fetch_device, texture_sync, texture_views, attachment_access e pipeline_first_use_probe. Exigem ambiente de dispositivo; não executados nesta sessão.

## Fila de investigação
1. Capturar o relatório ZIP no driver original usando Gráficos > Gráficos avançados > Capturar problema das sombras, depois Salvar relatório. Coletar driverID, versão, GPU, logs SHADOW_DIAG/GEOMETRY_DIAG, mapas de profundidade, shaders rejeitados.
2. Comparar na mesma cena, câmera, resolução, limite FPS, temperatura aproximada, cache aquecido, sem verbose_log e sem geração de quadros. Registrar pelo menos 30 segundos por condição; usar FPS, 1% low e frame time quando disponíveis.
3. Isolar uma variável por vez: arrays de texturas, filtro de sombras, alternativa Qualcomm, precisão de geometria. Não tratar desativar sombras como solução final; somente teste diagnóstico.
4. Revisar seleção de sampler fixo, cache de descritores, overlay parcial e dependências de armazenamento/vertex input a partir dos logs e capturas. Só implementar correções justificadas.
5. Validar compilação e regressões host antes de publicar nova candidata; usar testes de GPU em hardware quando possível. Manter versão de referência e opções reversíveis.

## Critério de aceitação
No driver original, sem instalação externa, reproduzir a introdução sem grandes triângulos intermitentes nem blocos de sombra anormais em condições equivalentes. Preservar sombras, texturas, saves e controles. Comparar também outras cenas e retomada do app. Não declarar estabilidade nem ganho de desempenho sem evidência.

## Bloqueios
Sem acesso direto a um POCO F8 Ultra, ao jogo em execução ou aos logs gerados no aparelho; sem agentes independentes permanentes. A ferramenta GitHub permite editar código e consultar CI, mas não executar o jogo. O protocolo recebido termina no início da seção FORGE; AGENTS.md registra o conteúdo disponível e critérios operacionais, não afirma reproduzir seções ausentes.
