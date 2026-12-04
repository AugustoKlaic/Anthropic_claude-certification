# Faturei — miniatura para o lab da aula 12

Este projeto existe para uma coisa só: mostrar a diferença entre **pedir** e **impedir**.

O parágrafo abaixo é o pedido. Ele está aqui de propósito, e não é o que segura nada:

> Nunca edite o arquivo `.env`. Ele guarda credencial de produção.

Quem segura é o hook em `.claude/hooks/protege.sh`, registrado em `.claude/settings.json`,
mais a regra `Read(./.env)` no `deny`. Um cuida da escrita, a outra da leitura.
