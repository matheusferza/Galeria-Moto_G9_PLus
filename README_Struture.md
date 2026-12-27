# Memory Gallery

Galeria Android offline em Kotlin e Jetpack Compose. Versão 1.0.

## Estrutura

- `app/src/main/java/br/com/memorygallery/media` consulta o MediaStore com Paging 3 e observa alterações.
- `AlbumRepository.kt` organiza os álbuns por volume e pasta e executa cópias e movimentações.
- `app/src/main/java/br/com/memorygallery/viewmodel` mantém o fluxo paginado no ciclo de vida da tela.
- `app/src/main/java/br/com/memorygallery/ui` contém a grade, o visualizador e o player Media3.
- `app/src/main/res` contém o tema e o ícone próprio.
- `MainActivity.kt` gerencia as permissões e a entrada do aplicativo.

## Etapas

1. Permissões, grade por data, miniaturas e visualizador com zoom e vídeo.
2. Álbuns, criação, cópia e movimentação.
3. Seleção múltipla, favoritos com Room e lixeira com retenção de 30 dias.
4. Busca e edição básica com salvamento como cópia.
5. Testes de dispositivo, otimização e distribuição.

As etapas 1 a 4 estão implementadas. O aplicativo não solicita acesso à internet e não inclui anúncios ou rastreamento.

## Navegação e álbuns

- **Imagens** mostra as fotos e os vídeos agrupados por data.
- **Álbuns** agrupa as mídias por pasta e volume. O botão **+** cria um álbum.
- Pressione uma miniatura por alguns instantes para selecioná-la. Toque nas demais para adicionar ou remover itens. Use **Copiar** ou **Mover** e escolha o álbum de destino.
- Um álbum vazio criado no Memory Gallery fica registrado no aplicativo. A pasta física é criada pelo MediaStore ao salvar a primeira mídia.
- A barra inferior oferece **Imagens**, **Álbuns**, **Favoritos** e **Menu**.
- No visualizador, toque no coração para adicionar ou remover um favorito. Também é possível favoritar mídias selecionadas por toque longo.
- Após selecionar uma mídia por toque longo, arraste sobre outras miniaturas para selecioná-las. Use a barra de ações para compartilhar ou enviar à lixeira.
- A lixeira permite restaurar e excluir definitivamente após confirmação. No Android 11 ou posterior, ela usa a lixeira do MediaStore. No Android 10, as cópias ficam no armazenamento privado do Memory Gallery e são removidas após 30 dias quando a lixeira é consultada.
- O menu oferece a visualização de vídeos, a lixeira, os arquivos dos últimos sete dias e as configurações de tema e acesso. Sugestões, localizações e álbuns compartilhados estão reservados para etapas posteriores.
- Na aba **Imagens**, toque na lupa para pesquisar pelo nome ou pela pasta do álbum. O filtro de data pode ser combinado com a busca.
- Abra uma foto e toque no lápis para editar. Arraste as bordas ou os cantos do corte, ajuste brilho e contraste ou gire a imagem. **Salvar cópia** grava em `Pictures/Memory Gallery` e preserva o original.
- A edição limita a saída a 12 megapixels e 4096 pixels no maior lado para controlar o uso de memória. A cópia é JPEG ou PNG quando há transparência e não preserva todos os metadados EXIF.
- Ao mover entre volumes, o Memory Gallery copia e verifica o tamanho antes de solicitar a exclusão do original. Se a exclusão for recusada, a cópia pode permanecer no destino.

## Compilar

Instale o JDK 17 ou 21 e o Android SDK com a plataforma 36. Configure `ANDROID_HOME` ou crie `local.properties` com `sdk.dir=C:/Android/Sdk`, ajustando o caminho.

No Windows, na raiz do projeto:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração fica em `app/build/outputs/apk/debug/app-debug.apk`. A primeira compilação precisa de internet no computador para baixar o Gradle e as dependências.

## Instalar no Moto G9 Plus

Ative as opções do desenvolvedor e a depuração USB no celular. Conecte o aparelho e autorize a depuração. Com o Android Platform Tools instalado:

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Também é possível transferir o APK e abri-lo pelo gerenciador de arquivos, permitindo a instalação dessa origem quando o Android solicitar. Para distribuição, gere um APK de release assinado com sua própria chave no Android Studio.

## Versão final e assinatura

Para gerar o APK otimizado de distribuição:

```powershell
.\gradlew.bat :app:assembleRelease
```

O arquivo fica em `app/build/outputs/apk/release/app-release.apk`. A assinatura usa a configuração local `%USERPROFILE%\.android\lume-signing.properties` e a chave `lume-release.p12` na mesma pasta. Guarde uma cópia segura da chave e da senha. Elas são necessárias para publicar atualizações com a mesma assinatura.

O APK de distribuição usa uma chave diferente da depuração. O Android não permite instalá-lo por cima do Memory Gallery de depuração. Para atualizar a instalação de desenvolvimento preservando os dados, use a variante local otimizada:

```powershell
.\gradlew.bat :app:assembleLocalRelease
adb install -r app/build/outputs/apk/localRelease/app-localRelease.apk
```

A variante local usa a chave de depuração e serve para testes no aparelho. Para trocar a assinatura de uma instalação existente, seria necessário desinstalar o app, o que apaga os dados privados, incluindo favoritos e a lixeira privada.

## Verificações

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

Os relatórios ficam em `app/build/reports`.

## Compatibilidade

O mínimo é Android 10 (API 29). No Android 10 a leitura usa `READ_EXTERNAL_STORAGE`. No Android 13 ou posterior são solicitadas permissões de fotos e vídeos separadas. No Android 14 ou posterior também é tratado o acesso a mídias selecionadas. Se o acesso for recusado, a tela oferece nova solicitação e acesso às configurações.

No Android 11 ou posterior, movimentações podem abrir a confirmação do sistema. No Android 10, o consentimento pode ser solicitado item a item. A cópia preserva o arquivo original.
