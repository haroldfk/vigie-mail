#!/usr/bin/env sh
# Vérifie qu'un message de commit respecte la convention du projet :
#
#   type(scope): description
#
# Exemples : feat(backend): ajoute l'analyse des redirections
#            fix(ci): corrige le cache Maven
#            docs(readme): ajoute la maquette
#
# Usage : scripts/check-commit-msg.sh <fichier-du-message>
#         echo "feat(api): message" | scripts/check-commit-msg.sh -

TYPES="feat|fix|docs|style|refactor|perf|test|build|ci|chore|revert"
SCOPES="backend|worker|frontend|gmail|outlook|infra|ci|docs|readme|samples|deps|security|repo"
MAX_LENGTH=72

file="${1:--}"
if [ "$file" = "-" ]; then
  message=$(cat)
else
  message=$(cat "$file")
fi

# Première ligne non vide qui n'est pas un commentaire Git.
subject=$(printf '%s\n' "$message" | grep -v '^#' | sed '/^[[:space:]]*$/d' | head -n 1)

# Messages générés par Git : fusions, annulations, fixup/squash pendant un rebase.
case "$subject" in
  "Merge "*|"Revert \""*|"fixup! "*|"squash! "*|"amend! "*) exit 0 ;;
esac

pattern="^($TYPES)\(($SCOPES)\)!?: [^ ].*$"

if ! printf '%s\n' "$subject" | grep -Eq "$pattern"; then
  cat >&2 <<MSG

✖ Message de commit refusé :
    $subject

  Format attendu :  type(scope): description
  Exemple       :  feat(backend): ajoute l'analyse des redirections

  Types  : $(echo "$TYPES" | tr '|' ' ')
  Scopes : $(echo "$SCOPES" | tr '|' ' ')

  Voir CONTRIBUTING.md.
MSG
  exit 1
fi

length=$(printf '%s' "$subject" | wc -m | tr -d ' ')
if [ "$length" -gt "$MAX_LENGTH" ]; then
  echo "" >&2
  echo "✖ Première ligne trop longue : $length caractères (maximum $MAX_LENGTH)." >&2
  echo "  Détaillez dans le corps du message, après une ligne vide." >&2
  exit 1
fi

exit 0
