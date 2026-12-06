#!/usr/bin/env bash
# Turns the slides into the images the report appendix shows. Run it again after changing the .pptx.
# Needs LibreOffice (soffice) and poppler (pdftoppm).
set -euo pipefail
cd "$(dirname "$0")"

tmp=$(mktemp -d)
soffice --headless --convert-to pdf --outdir "$tmp" Microservices-Presentation.pptx > /dev/null
rm -rf slides
mkdir slides
pdftoppm -jpeg -jpegopt quality=75 -scale-to-x 1000 -scale-to-y -1 "$tmp/Microservices-Presentation.pdf" slides/slide
rm -rf "$tmp"

# The appendix lists every slide, two to a row
{
  printf '# Appendix: Paper Talk Slides {#appendix-slides .unnumbered}\n\n'
  printf '<!--\nOwner: Bharat. Made by report/part2/presentation/export.sh, so run that instead of editing this file.\n-->\n\n'
  printf 'The slides from our paper talk on Chen et al. (2017), given in class on 18 November 2026.\n\n'
  printf '::: {.grid columns=2}\n'
  for slide in slides/*.jpg; do
    printf '![](../presentation/%s){width=100%%}\n\n' "$slide"
  done
  printf ':::\n'
} > ../sections/11-appendix-slides.md

echo "Exported $(find slides -name '*.jpg' | wc -l | tr -d ' ') slides and updated sections/11-appendix-slides.md"
