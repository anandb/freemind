#!/usr/bin/env bash
# Regenerate the PNG renditions used by ImageFactory. SVG files remain the
# editable source, but the running application never invokes Batik for icons.
set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
sizes=${SVG_ICON_SIZES:-"16 32 64 128"}
jobs=${SVG_ICON_RENDER_JOBS:-8}

if ! command -v rsvg-convert >/dev/null 2>&1; then
    echo "error: rsvg-convert is required to regenerate SVG icon renditions" >&2
    exit 1
fi

export SVG_ICON_SIZES="$sizes"
find "$root/images" -type f -name '*.svg' -print0 \
    | xargs -0 -n 1 -P "$jobs" bash -c '
        svg=$1
        base=${svg%.svg}
        for size in $SVG_ICON_SIZES; do
            rsvg-convert -w "$size" -h "$size" \
                -o "${base}_${size}.png" "$svg"
        done
    ' _

echo "Rendered SVG icons at: $sizes"
