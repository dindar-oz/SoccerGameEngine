#!/bin/sh
# Usage: ./soccer.sh run [options] [teamA] [teamB]
#        ./soccer.sh tournament [options] team1 team2 ...
#        ./soccer.sh test
set -e
cd "$(dirname "$0")"

cmd="${1:-run}"
[ $# -gt 0 ] && shift

case "$cmd" in
    run)        main=soccer.SoccerMatch;         src="src" ;;
    tournament) main=soccer.Tournament;          src="src" ;;
    test)       main=soccer.internal.EngineTests; src="src test" ;;
    *) echo "Unknown command \"$cmd\". Use: run, tournament or test." >&2; exit 2 ;;
esac

rm -rf build/classes
mkdir -p build/classes
find $src -name '*.java' > build/sources.txt
javac -nowarn -encoding UTF-8 -d build/classes -cp 'lib/*' @build/sources.txt
exec java -cp "build/classes:lib/*" "$main" "$@"
