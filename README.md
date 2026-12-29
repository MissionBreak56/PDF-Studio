# PDF Studio

**PDF Studio** é um aplicativo Android para digitalizar, organizar, editar e gerenciar documentos PDF diretamente no celular. O projeto é mantido por **MissionBreak56**.

Repositório oficial: https://github.com/MissionBreak56/PDF-Studio

## Download

A versão mais recente está na página de [releases](https://github.com/MissionBreak56/PDF-Studio/releases/latest).

| Arquivo | Quando usar |
| --- | --- |
| `pdf-studio-<versão>-arm64-v8a.apk` | Maioria dos celulares atuais |
| `pdf-studio-<versão>-armeabi-v7a.apk` | Aparelhos ARM de 32 bits |
| `pdf-studio-<versão>-x86_64.apk` | Emuladores e dispositivos x86 |
| `pdf-studio-<versão>-universal.apk` | Quando não souber a arquitetura (arquivo maior) |

## Sobre o aplicativo

O PDF Studio reúne ferramentas de PDF e scanner de documentos em uma interface fixa em modo escuro e totalmente em português brasileiro. O processamento dos documentos acontece localmente no aparelho.

### Recursos

- Digitalização de documentos com detecção de bordas, captura automática ou manual, flash e seleção de câmera.
- Ajuste de páginas digitalizadas: recorte, rotação, filtros, brilho, contraste e marcações.
- OCR local para tornar digitalizações pesquisáveis e permitir copiar o texto reconhecido.
- Ferramentas para combinar, dividir, reorganizar, girar, recortar, redimensionar e comprimir PDFs.
- Preenchimento e assinatura, marca d'água, numeração, ocultação de conteúdo e edição de metadados.
- Proteção por senha e remoção de senha de arquivos autorizados.
- Visualizador integrado com zoom, pesquisa, seleção de texto, links e miniaturas quando compatível com o Android.
- Gerenciamento de arquivos e pastas, pesquisa, renomeação, movimentação, compartilhamento e cópia para pastas do dispositivo.
- Exportação para Word e imagens, com visualização interna de arquivos DOCX.
- Fluxos de trabalho para encadear ferramentas e processar documentos.

## Identidade e compatibilidade

- Nome: PDF Studio
- Identificador Android: `com.pdfstudio.app`
- Versão atual do código: `3.0.4`
- Idioma: português brasileiro (PT-BR)
- Aparência: modo escuro fixo
- Android mínimo: 7.0 (API 24)

## Privacidade

Os arquivos são processados no dispositivo e permanecem no armazenamento privado do aplicativo até que o usuário escolha exportá-los ou compartilhá-los. O aplicativo não exige cadastro e não inclui publicidade ou analytics. A conexão com a internet é usada para consultar informações de atualização no repositório oficial.

Use a opção **Salvar no dispositivo** para criar uma cópia em uma pasta escolhida, inclusive em Downloads. A exportação não substitui o arquivo original salvo no aplicativo.

## Permissões

- **Câmera:** digitalização de documentos.
- **Internet:** consulta de atualizações.
- **Acesso a todos os arquivos:** gerenciamento dos arquivos do telefone, em versões do Android que oferecem essa permissão.

## Tecnologias

- Kotlin e Jetpack Compose com Material 3.
- AndroidX Navigation e componentes AndroidX.
- PdfBox-Android e Android PdfRenderer para operações com PDF.
- Jetpack PDF para visualização compatível.
- CameraX e OpenCV 5.1 para digitalização e detecção de páginas.
- ML Kit Text Recognition para OCR local.
- ZXing para leitura de códigos QR.

## Compilação

Requisitos: JDK 17, Android SDK e Android Studio (opcional). O projeto usa Gradle Wrapper.

```bash
# APK de depuração
./gradlew :app:assembleDebug

# Testes unitários
./gradlew :app:testReleaseUnitTest

# Testes instrumentados em um dispositivo conectado
./gradlew :app:connectedDebugAndroidTest -PsideBySide
```

O APK de depuração fica em `app/build/outputs/apk/debug/`. A opção `-PsideBySide` instala a versão de teste separadamente para evitar sobrescrever os dados da instalação principal.

## Automação do repositório

O GitHub Actions executa validação do Gradle Wrapper, testes unitários, testes instrumentados em emulador, compilação Kotlin e geração dos APKs otimizado e de depuração em alterações enviadas à branch `main` e em pull requests. O APK de CI fica disponível como artefato por 14 dias.

Uma tag `v<versão>`, igual ao `versionName`, gera os APKs assinados e publica a release. São necessárias as notas da versão no `CHANGELOG.md` e os secrets `UPLOAD_KEYSTORE_BASE64`, `UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_ALIAS` e `UPLOAD_KEY_PASSWORD`.

O Dependabot verifica semanalmente atualizações das dependências Gradle e das GitHub Actions.

## Estrutura

- `app/src/main/`: código do aplicativo Android.
- `app/src/test/`: testes unitários.
- `app/src/androidTest/`: testes instrumentados.
- `docs/`: documentação do projeto.
- `store-screenshots/`: imagens de apresentação do aplicativo.
- `.github/workflows/`: automações de integração contínua.

## Desenvolvimento e contribuições

Relate problemas e acompanhe as alterações pela aba [Issues](https://github.com/MissionBreak56/PDF-Studio/issues) do repositório. Use os modelos de bug e sugestão de funcionalidade para fornecer informações úteis.

Consulte o [histórico de alterações](CHANGELOG.md) antes de atualizar. Para reportar uma possível vulnerabilidade, siga a [política de segurança](SECURITY.md) e não publique detalhes sensíveis em Issues públicas.

## Licenças

O projeto utiliza bibliotecas de terceiros. Consulte `THIRD_PARTY_NOTICES.md` e `LICENSE` para os avisos e condições de distribuição aplicáveis.

## Testes manuais

O roteiro de validação em aparelho físico está em [docs/TESTES-MANUAIS.md](docs/TESTES-MANUAIS.md). Ele cobre importação, leitura, edição, preservação dos originais, exportação, DOCX, scanner, OCR e recuperação após interrupções. Registre os resultados antes de considerar uma versão pronta para distribuição.
