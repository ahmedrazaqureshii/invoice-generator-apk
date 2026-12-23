#!/usr/bin/env bash
# Render every template off-device to /tmp/invoice-previews for visual checks.
set -euo pipefail
cd "$(dirname "$0")/../.."
# Needs a JDK on PATH, or set JAVA_HOME.
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
OUT=/tmp/invoice-render-classes
rm -rf "$OUT" /tmp/invoice-previews
mkdir -p "$OUT"
javac -d "$OUT" \
  $(find test/render/stubs -name '*.java') \
  src/com/ahmed/invoicegenerator/Money.java \
  src/com/ahmed/invoicegenerator/Dates.java \
  src/com/ahmed/invoicegenerator/ImageMath.java \
  src/com/ahmed/invoicegenerator/Templates.java \
  src/com/ahmed/invoicegenerator/Invoice.java \
  src/com/ahmed/invoicegenerator/InvoicePdf.java \
  test/render/RenderTemplates.java
java -Djava.awt.headless=true -cp "$OUT" com.ahmed.invoicegenerator.RenderTemplates /tmp/invoice-previews
ls /tmp/invoice-previews
