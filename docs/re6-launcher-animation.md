# Launcher RE6: referências fornecidas pelo usuário

Logo recortado do PNG enviado (90 × 160, WebP com transparência). Fundo da cidade baseado na arte enviada (768 × 432, sem desfoque artificial, com brilho moderado). Ambos os arquivos são pequenos e incorporados ao APK. A animação real desenha neblina, chuva, partículas e seleção sobre os controles nativos; o GIF conceitual não é usado como interface. O fundo estático celular permanece na engrenagem durante o jogo. O timer do launcher roda a cada 34 ms, para quando a atividade pausa e respeita a configuração de animações do Android. A tela de instalação continua acessível por Configurações.

O turbo Adreno foi retirado do menu e forçado a desligado no Java; a configuração antiga é removida ao iniciar pelo launcher. Os testes de GPU e sincronização foram movidos para Sistema > Testes avançados. Mantidas as correções de compatibilidade existentes; não se altera driver, resolução, saves ou arquivos do jogo. Efeitos sonoros: navegação padrão Android, não áudio extraído do jogo.

## Revisão de composição e presets

O conceito aprovado é referência de layout, não uma captura do aplicativo: marca e símbolo 6 juntos à esquerda, seleção abaixo do texto, menu centralizado e barras Android ocultas (reaparecem por gesto). Fundo atualizado com a arte original da cidade fornecida pelo usuário, não o cenário vazio da montagem conceitual. As animações de chuva, névoa e partículas foram preservadas com menor intensidade.

Presets gráficos: Baixo (540p, sem sombras e AF desligado), Médio (720p, sombras, filtragem padrão de pelo menos 4x), Alto (1080p, sombras, AF 16x). A resolução é a base em 16:9; o ajuste de proporção continua independente. Os perfis deixam FPS, driver e correções de compatibilidade intactos. O menu calcula o nome do perfil pelas opções atuais e mostra Personalizado quando divergirem. Resolução e filtragem exigem reiniciar o jogo. O perfil selecionado elimina os marcadores antigos do modo leve, que não é mais exibido.

## Recuperação de abertura

Após relato de fechamento na abertura do APK e325f4f, restaurados exatamente os blobs de SetupActivity.java, Re6LauncherArt.java e re6_city.webp de 3df1ac1 (versão que o usuário abriu e fotografou). A composição, o fundo mais nítido e o fullscreen experimental da revisão posterior estão temporariamente revertidos. Os presets gráficos e seus testes continuam presentes; nenhuma mudança em dados, drivers ou saves. Causa do fechamento ainda não confirmada sem logcat do dispositivo.

## Refino conservador após recuperação

Base: 1ab8f10, confirmada pelo usuário como funcional. Alterações limitadas a SetupActivity (composição, painel, indicador informativo de preset e foco) e Re6LauncherArt (intensidade de névoa e posição do feixe). Mantidos os mesmos assets comprovados, inicialização, permissões, configuração das barras Android, temporizador, drivers, saves e runtime. Nenhum fullscreen experimental. A leitura do preset tem fallback visual. A imagem de referência guia a composição, não é inserida como tela de botões. Compilação não substitui teste no aparelho.

## Menu celular e seleção sem retângulo

Referências: https://www.wsgf.org/dr/resident-evil-6/en e https://www.mobygames.com/game/58397/resident-evil-6/screenshots/ps3/593168/ . A tela principal combina o logo fornecido pelo usuário à esquerda, opções em coluna à direita e fundo celular azul-violeta animado. O cenário urbano permanece nas outras telas. O realce usa halo elíptico radial com alpha zero nas extremidades e feixe horizontal afilado, sem drawRect na classe Flare; também desativa o destaque retangular de foco padrão do Android. Mantidos o temporizador anterior, os mesmos assets, barras do sistema e lógica de abertura do jogo. Sem alterações nos presets ou runtime.

## Launcher minimalista de cena única

Referências de navegação: Steam Big Picture (https://help.steampowered.com/en/faqs/view/3725-76D3-3F31-FB63), Playnite (https://playnite.link/) e Aniki Lite (https://github.com/Mike-Aniki/Aniki-Lite); identidade RE6 preservada conforme manual da Capcom. Menu principal disponível antes de selecionar os arquivos; permissão solicitada quando necessária; navegador de pastas, verificação e seletor de qualidade em diálogos. O driver continua em sua atividade especializada. A nova atmosfera índigo/violeta não desenha a malha celular no launcher. Seleção por duas luzes radiais difusas, sem feixe sólido. Preservada a rotina startGame e a escolha automática do diretório de dados. Sem mudanças em fullscreen, runtime ou drivers. Validar instalação limpa, migração, cancelamento do seletor, pasta inválida, retorno da permissão e abertura do jogo em hardware.

## Remoção de presets gráficos e opções de log

O launcher não mostra mais o preset e o diálogo Configurações reúne pasta de dados, pasta do jogo e driver. A engrenagem mantém os ajustes gráficos individuais e a página Compatibilidade (geometria, shaders e drivers), sem a seção Log, captura de diagnóstico ou exportação de relatório. As opções de diagnóstico detalhado anteriormente habilitadas são desligadas antes de iniciar pelo launcher, inclusive flags legadas. Logs essenciais de falha permanecem no runtime; não são apagados arquivos de log existentes. As escolhas gráficas já gravadas são preservadas. O teste de INI verifica a desativação e a preservação das escolhas.

## Tela inicial simplificada

A pedido do usuário, substituída a tela temática por um formulário estático de duas pastas e botão Iniciar jogo. Sem animação, menu de navegação, driver ou presets na abertura. Instalações existentes mantêm os caminhos anteriores; instalações novas precisam selecionar a pasta do jogo e a raiz de dados. Os saves ficam em <dados>/save, e a raiz também contém configurações e cache. Alterar a raiz requer confirmação, sem mover ou apagar saves antigos. A rotina de início do jogo permanece idêntica. Validar seleção de pastas em instalação nova e atualização no aparelho.

## Engrenagem arredondada e simplificada

Painel de 22dp, linhas de 14dp, seletores arredondados, tipografia sans-serif e abas em cápsulas. Removidos fundo celular, realces luminosos e divisórias decorativas. Páginas de gráficos avançados, compatibilidade de baixo nível e testes experimentais não são mais expostas; flags e mecanismos existentes são preservados. Desempenho oferece memória, pré-aquecimento e shaders assíncronos. Ocultados modo de desenho GPU dos controles, filtro experimental de sombras e contador de compilação. Mantidos resolução, proporção, FPS, sombras, filtragem, drivers, geração de quadros, filtros, controles, saves, multiplayer e mods. Nenhum ajuste salvo é redefinido pela atualização. Tela inicial de duas pastas não modificada.
