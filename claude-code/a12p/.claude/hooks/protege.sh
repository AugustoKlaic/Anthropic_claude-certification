#!/bin/bash
# protege.sh — o hook da camada 3, quase como a documentação o escreve.
#
# Roda em PreToolUse, antes de Edit e Write. Lê o JSON do evento no stdin, tira o caminho do
# arquivo e compara com a lista de protegidos. Quando casa: escreve o motivo no stderr e
# SAI COM 2 — o código que bloqueia. Não há nada aqui que dependa de o modelo cooperar.

INPUT=$(cat)

# Diferença em relação ao original: o jq é o jeito da documentação, mas não vem no Windows. Sem ele a
# linha abaixo falha, FILE_PATH fica vazio, nada casa e o script sai com 0: o hook "funciona" e deixa
# tudo passar. Por isso, sem jq, o caminho sai por sed (que o Git Bash tem).
if command -v jq >/dev/null 2>&1; then
  FILE_PATH=$(echo "$INPUT" | jq -r '.tool_input.file_path // empty')
else
  FILE_PATH=$(echo "$INPUT" | sed -n 's/.*"file_path"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')
fi

# Normaliza a barra invertida do Windows para os padrões abaixo casarem.
FILE_PATH="${FILE_PATH//\\//}"

PROTEGIDOS=(".env" "package-lock.json" ".git/")

for padrao in "${PROTEGIDOS[@]}"; do
  if [[ "$FILE_PATH" == *"$padrao"* ]]; then
    echo "Bloqueado pelo hook: $FILE_PATH casa com o padrao protegido '$padrao'." >&2
    exit 2
  fi
done

exit 0
