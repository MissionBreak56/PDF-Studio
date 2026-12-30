# Plano de testes manuais — PDF Studio

Este roteiro complementa os testes automatizados. A validação deve ser feita em um aparelho físico, preferencialmente no Samsung Galaxy A01 usado como dispositivo de referência do projeto.

## Preparação

- [ ] Registrar versão instalada e versão do Android.
- [ ] Confirmar espaço livre suficiente.
- [ ] Separar arquivos de teste não sensíveis: PDF de uma página, PDF com várias páginas, PDF pesquisável, PDF digitalizado, DOCX com texto e imagens e imagens JPG/PNG.
- [ ] Manter cópias dos arquivos originais para comparação.
- [ ] Instalar a versão de teste sem apagar os dados da instalação principal.

## Casos de teste

### Inicialização e navegação

- [ ] Abrir o aplicativo após instalação limpa.
- [ ] Navegar pelas telas principais e retornar sem travamentos.
- [ ] Fechar e abrir novamente o aplicativo.
- [ ] Confirmar que o modo escuro e os textos em PT-BR permanecem consistentes.

### Importação e leitura de PDF

- [ ] Importar um PDF por meio do seletor de arquivos do Android.
- [ ] Abrir um PDF com várias páginas.
- [ ] Testar zoom, rolagem, miniaturas e pesquisa quando disponíveis.
- [ ] Abrir links e selecionar/copiar texto em um PDF pesquisável.
- [ ] Confirmar o comportamento com um PDF digitalizado sem camada de texto.

### Edição e preservação dos arquivos

- [ ] Executar uma operação de edição em uma cópia de teste.
- [ ] Combinar ou dividir PDFs de teste.
- [ ] Reorganizar e girar páginas.
- [ ] Salvar o resultado e reabri-lo.
- [ ] Comparar o arquivo original com a cópia editada para confirmar que o original não foi sobrescrito indevidamente.

### Salvar e exportar

- [ ] Usar **Salvar no dispositivo** em um arquivo na área Salvos.
- [ ] Escolher Downloads como destino.
- [ ] Confirmar que o arquivo exportado existe e abre corretamente.
- [ ] Exportar para outra pasta acessível pelo seletor do Android.
- [ ] Cancelar uma exportação e confirmar que o aplicativo retorna ao estado normal.
- [ ] Repetir a exportação com um nome de arquivo que já exista e verificar o tratamento de conflito.

### DOCX e imagens

- [ ] Abrir um DOCX com texto.
- [ ] Abrir um DOCX com texto e imagens incorporadas.
- [ ] Verificar ordem, legibilidade e rolagem do conteúdo.
- [ ] Exportar um documento para imagem e conferir o resultado.

### Scanner e OCR

- [ ] Capturar uma página pela câmera.
- [ ] Testar captura manual e automática quando disponíveis.
- [ ] Ajustar recorte, rotação e filtros.
- [ ] Executar OCR em uma página com texto legível.
- [ ] Conferir o texto reconhecido e a possibilidade de copiá-lo.

### Atualizador integrado

- [ ] Consultar atualizações com conexão disponível e confirmar a identificação da versão mais recente.
- [ ] Confirmar que o APK selecionado corresponde à arquitetura do aparelho ou usa o universal como alternativa.
- [ ] Iniciar o download e verificar se o progresso chega a 100%.
- [ ] Interromper a conexão durante o download e confirmar que o arquivo parcial é descartado e uma nova tentativa funciona.
- [ ] Confirmar que um APK com hash SHA-256 incorreto é rejeitado.
- [ ] Confirmar que um APK inválido, de outro pacote ou com versão incompatível não é instalado.
- [ ] Confirmar que o Android solicita autorização para instalar apps desta origem quando necessário.
- [ ] Confirmar que o instalador oficial do Android é aberto e exige aprovação explícita.
- [ ] Confirmar que cancelar a instalação mantém a versão atual e os documentos do usuário.

### Robustez e recuperação

- [ ] Repetir operações após alternar para outro aplicativo e retornar.
- [ ] Girar o aparelho durante uma operação, quando a tela permitir.
- [ ] Testar cancelamento durante uma operação demorada.
- [ ] Testar acesso negado no seletor de arquivos.
- [ ] Confirmar mensagem clara quando um arquivo inválido ou incompatível for aberto.
- [ ] Confirmar que falhas em um arquivo não impedem a abertura de outros documentos.

## Registro de resultados

Para cada caso, registrar:

| Campo | Informação |
|---|---|
| Resultado | Aprovado / Reprovado / Não testado |
| Versão do app | |
| Android e aparelho | |
| Caso de teste | |
| Evidência ou log | |
| Observação | |

Não usar documentos pessoais, bancários, médicos ou outros arquivos sensíveis nos testes. Não considerar um caso aprovado sem executar o fluxo no aparelho físico.
