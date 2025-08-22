#!/bin/bash
# Convert image to SGDK format: 240px width, 8-bit colormap, 16 colors, transparency

if [ $# -eq 0 ]; then
    echo "Usage: $0 <input_image> [output_image]"
    echo "Converts input image to SGDK format: 240px width, 8-bit colormap, 16 colors"
    exit 1
fi

input_image="$1"
output_image="${2:-${input_image%.*}_sgdk.png}"

# Check if input file exists
if [ ! -f "$input_image" ]; then
    echo "Error: Input file '$input_image' not found"
    exit 1
fi

# Convert to SGDK format: 240px width, 8-bit colormap, 16 colors, maintain aspect ratio
magick "$input_image" -resize 240x -colors 16 -depth 4 -type PaletteAlpha -filter Point -ordered-dither o8x8,16 "$output_image"

echo "Converted '$input_image' to '$output_image' (240px width, 8-bit, 16 colors)"
