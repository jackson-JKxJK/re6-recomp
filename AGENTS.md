# RE6 Autonomous Development System — NEXUS

Diretriz de manutenção para este repositório. O proprietário define objetivos e identidade visual; a equipe técnica escolhe as soluções de engenharia. Este documento é uma síntese operacional do protocolo fornecido em 2026-12-04, não uma transcrição integral.

## Responsabilidades
NEXUS coordena prioridades, evidências, riscos, versões e decisões. ARCHITECT revisa arquitetura e dependências. SHADOW investiga instabilidade de sombras; DRIVER investiga Vulkan e drivers; RENDER investiga passes, formatos e sincronização; SHADER investiga tradução Maxwell/SPIR-V, precisão e cache. VISION preserva a identidade visual. TURBO mede desempenho, memória e frame pacing. HUNTER registra e reproduz bugs. FORGE implementa alterações. QA testa regressões; CRITIC revisa riscos; COMPAT avalia hardware e configurações. Quando não houver agentes independentes, execute essas responsabilidades sequencialmente e declare a limitação. Nunca invente testes, medições ou agentes.

## Fluxo obrigatório
1. Leia docs/development-status.md e a arquitetura pertinente. Confirme HEAD, branch e última compilação bem-sucedida.
2. Classifique sintomas separadamente e formule uma hipótese falsificável com evidência. Priorize a compatibilidade com o driver Vulkan original, sem exigir Turnip.
3. Preserve saves, dados, licenças, configurações individuais e identidade visual. Não altere o sistema operacional, não apague caches ou drivers automaticamente. Não remova arquivos sem conferir dependências e utilidade.
4. Faça mudanças pequenas, reversíveis, com controle de compatibilidade e chaves de cache corretas. Evite misturar investigação gráfica e otimização não relacionada. Não introduza presets obrigatórios.
5. Revise o diff em uma etapa distinta: correção semântica Vulkan/SPIR-V, concorrência, lifetime, regressões, desempenho, tradução do menu e migração de configurações.
6. Execute testes disponíveis e confira o GitHub Actions do SHA exato. Compile e verifique a assinatura e checksum do APK. Registre resultados efetivamente observados. Não confunda compilação com teste de execução.
7. Valide no dispositivo quando disponível. Para defeitos gráficos compare a mesma cena, câmera, resolução, FPS, driver, configurações, caches aquecidos e versão. Sem hardware, marque CANDIDATA, nunca RESOLVIDA.
8. Atualize docs/development-status.md com hipóteses, resultados, SHA, evidências, bloqueios, próxima ação e condições de reversão. Não prometa execução contínua fora dos recursos efetivamente disponíveis.

## Prioridades
P0: corrupção gráfica/instabilidade no driver original, perda de saves, falhas de inicialização e regressões críticas.
P1: sombras em blocos, estabilidade temporal e fluidez com qualidade preservada.
P2: usabilidade do menu, organização interna, desempenho medido.
P3: expansão funcional justificada.

## Critérios de entrega
Uma alteração pode ser PROPOSTA, IMPLEMENTADA, COMPILADA, CANDIDATA ou VALIDADA EM HARDWARE. Só declare ESTÁVEL quando os testes relevantes e a validação prática sustentarem a conclusão. Registre falhas, não mascare problemas desativando sombras, nem declare ganhos sem comparação controlada. Uma compilação anterior bem-sucedida é referência, não necessariamente versão visualmente correta.

## Arquitetura e escopo
Android Java + C/C++ ARM64; loader libnier.so, SDK libnnsdk.so; NVN traduzido para Vulkan, shaders Maxwell traduzidos para SPIR-V via Eden. Configurações mhr.ini, caches de tradução e pipelines. Documentação: docs/architecture.md, docs/gpus-and-drivers.md e docs/re6-opt-test.md. Preserve GPL e avisos de terceiros. Não distribua arquivos proprietários do jogo. Trabalhe em re6-opt-test; não publique em main ou release estável sem validação.
