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

## Evidência de vídeo — 2026-12-04
Gravação 980020.mp4 fornecida pelo proprietário (174,6 s, HEVC, 2608×1200). Revisão por amostragem a cada cinco segundos e sequências a cada 250 ms nos trechos 45–47, 50–52, 120–122, 125–127 e 165–167 s (não todos os frames). O driver e o SHA do APK não são identificáveis na gravação.
- 45–52 s: regiões grandes e escuras do cenário da abertura aparecem/desaparecem abruptamente; créditos e sobreposição Android continuam visíveis. Registrar RE6-005 (P0, aberto): possível corrupção de passe, attachment, dados de geometria ou iluminação; não restringir ao shadow map.
- 120–127 s: variação de iluminação e regiões escuras no braço; luz da cena também varia, portanto nem toda mudança é necessariamente defeito.
- 165–167 s: personagem muito escuro no interior; sem referência do original não é possível classificar a iluminação como incorreta.
- Overlay DEBUG ON SLOW visível; valores de FPS variam por trecho. Não usar a gravação como benchmark controlado.
Próximo passo: relatório mhrise-report.zip capturado durante a abertura ou na cena da personagem, com GPU/driver, configurações, logs e render targets. Inspecionar primeiro as dependências de passe, preservação de attachments e leitura de overlays, separadamente da filtragem de sombras. Nenhuma nova mudança gráfica especulativa nesta revisão.

## Candidata: descritores de comparação válidos
Revisão estática encontrou fallback RGBA preto com sampler compareEnable=false para recursos Dref não resolvidos (inclusive arrays bindless), e chave de memo sem is_depth. Vulkan exige comparação habilitada para Dref; ver https://docs.vulkan.org/spec/latest/chapters/textures.html. Alteração e03fc50 cria recursos depth16 de reserva por dimensão, sampler de comparação ALWAYS somente quando recurso/sampler não está disponível ou é inválido, e diferencia Dref/estados de sampler na chave. A revisão subsequente adiciona visibilidade transfer->shader para inicialização de recursos de reserva. A comparação ALWAYS é fallback neutro para evitar comportamento indefinido, não substitui a correção de um recurso real ausente; SHADOW_DIAG registra samplers inválidos. Mapas e samplers reais válidos permanecem inalterados. Não há confirmação de que estes caminhos causam os sintomas da gravação. Requer teste no driver nativo e relatório para investigar vínculos ainda ausentes; não declarar resolução. 

## Retorno do teste — 2026-12-04
O proprietário informou que a candidata 0acac617 (run 47368525091, compilação concluída com sucesso) não resolveu o problema. A validação visual é negativa; não considerar RE6-001/RE6-002/RE6-005 resolvidos. O relatório ZIP ainda não foi disponibilizado, portanto não sabemos se houve fallback Dref, falhas de pipeline, recursos ausentes ou qual combinação de flags/driver estava ativa. A auditoria desta sessão confirma que o workaround gather Qualcomm continua ativo por padrão no A840 proprietário e aproxima o nível base; a opção de desligar já existe em Gráficos avançados. Não acumular outro workaround sem evidência. Próxima ação: obter relatório durante o defeito com configuração atual, sem mudar várias opções, e comparar separadamente o workaround Qualcomm desligado se necessário. Preservar a candidata compilada e não lançar novo APK gráfico apenas por esta revisão documental.

## Candidata: tradução de índices e primitive restart
Auditoria estática de executor.cpp encontrou dois erros verificáveis: a faixa de índices descartava 0xffff/0xffffffff mesmo em topologias sem restart, e a expansão de índices uint8 para uint16 não convertia 0xff em 0xffff quando o restart Vulkan estava ativo. A correção d06d320 usa o mesmo critério de topologia tanto na criação do pipeline como no cálculo das faixas, separa o cache por estado de restart e preserva o marcador na expansão de índices. Teste host index_restart_test.cpp adicionado em 3ebec3f e exigido no workflow dff190d. Não corrige índices personalizados de restart (já não suportados); não sabemos se o trecho da introdução usa esses caminhos. Alteração independente do driver; não há mudança de sombras, resolução, saves ou configurações. Status: implementada, aguardando CI e validação no aparelho. Relatório ZIP permanece necessário para confirmar a causa específica de RE6-001/005.

## Retorno Turnip V8 e revisão de eficiência/tema — 2026-12-04
O proprietário relata texturas corretas com Turnip V8, com glitches ocasionais que desaparecem rapidamente. Versão exata do driver/APK e FPS não informados; não declarar correção definitiva do driver proprietário nem benchmark. Run 47438222825 (3a5b168) confirmado bem-sucedido, incluindo o novo teste host de índices. A branch já contém especialização do scan de índices por largura/restart (141367e), diagnóstico de sombras opt-in para A840 (b5b7929), launcher carmesim (cc74385, 978aa2c), menu unificado e atalho Desempenho (040a438, f95f200).
Nesta revisão: 704ad58 evita duas consultas de contabilidade de thread por submit quando verbose_log está desligado; preserva a medição de frame time e o diagnóstico detalhado quando ativado. 03bbbf1 reutiliza gradientes e paths do fundo procedural entre redraws. db375aa/7c78577 unificam o seletor de driver com a paleta selecionada; 73c6c1e mostra o driver escolhido no launcher e atualiza a indicação ao voltar do seletor; 9fe0a4a atualiza a tradução do diagnóstico. Nenhuma mudança de resolução, sombras, precisão de geometria, seleção de driver, sincronização ou saves. Sem redução de qualidade; ganho de FPS e temperatura ainda não medido. Validar com Turnip V8 na mesma cena, mantendo configurações, e comparar frame time/FPS após aquecer caches. Driver nativo segue aberto.
