#!/usr/bin/env bash
# Redraw the PNG files that iOS and the README need. Run it only after changing a brand SVG.
set -euo pipefail
cd "$(dirname "$0")/../shared/design"
mkdir -p brand/png

render() { # source, output, width
  npx --yes @resvg/resvg-js-cli@2.6.2-beta.1 --no-system-font --font-dir fonts --log-level error --fit-width "$3" "$1" "$2"
}
for name in icon-ios icon-ios-dark icon-ios-tinted; do
  render "brand/$name.svg" "brand/png/$name.png" 1024
done
render brand/banner.svg ../../docs/assets/banner.png 2560
echo "png: rendered"
