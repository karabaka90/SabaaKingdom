MalekGPT — corpus documentaire
==============================

Placez ici les fichiers PDF (ex. al-Muwatta, ouvrages liés à l’école mālikite).

- Chemins pris en charge : classpath:docs/**/*.pdf
- Au démarrage du backend, les PDF sont découpés en segments, vectorisés (OpenAI embeddings) et stockés en mémoire.
- Sans PDF valide ou sans OPENAI_API_KEY réelle, le chat renverra un message d’absence de sources.

Ne commitez pas de fichiers sous copyright sans autorisation ; utilisez des éditions libres de droits lorsque c’est possible.
