#!/bin/bash
# go.sh [--vite|--vue] [noms...] : fabrique les modèles. --vite : brouillon ; --vue : images de contrôle dans $VUES, sans rien écrire dans le mod.
cd "$(dirname "$0")/../.."
"/c/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P tools/blender/atelier.py -- "$@" 2>&1 | grep --line-buffered "^==\|_loin\|Error\|line [0-9]\|Traceback"
