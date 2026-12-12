# Mapping state

1. All'inizio è necessario aspettare che le azioni correnti siano completate o spirate.
2. Poi si invia il comando di scan e si attende il cambio di stato a scan.
3. si attende il completamente dell'azione di scan
4. si invia il comando di rotate e si attende il cambio di stato a rotate.
5. si attende il completamento del comando di rotate
6. se non si è completato lo scan si ripete da passo 2

