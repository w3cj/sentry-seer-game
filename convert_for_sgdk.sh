#!/bin/bash

# SGDK Image Converter Script
# Converts images to the proper indexed color format expected by rescomp
#
# IMPORTANT:
# - For TMX tilemaps/tilesets used with MAP_AUTO_PALETTE, do NOT pre-quantize.
#   Keep your tileset as truecolor PNG and let rescomp build up to 4 palettes
#   (64 colors total) automatically. This preserves maximum color fidelity.
# - Use this script for single-palette assets (e.g., sprites) that must fit
#   into 16 colors (4bpp) only.
#
# Usage:
#   ./convert_for_sgdk.sh <input_image> [output_image]
#
# Tips:
#   - For pixel-art, ordered dithering can look better than error diffusion.
#     See notes near the conversion step for an alternative command.

set -e  # Exit on any error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to show usage
show_usage() {
    echo "SGDK Image Converter"
    echo "Converts images to 4-bit indexed color format for SGDK rescomp"
    echo ""
    echo "Usage: $0 <input_image> [output_image]"
    echo ""
    echo "Arguments:"
    echo "  input_image   Path to the input image file"
    echo "  output_image  Path to the output image file (optional)"
    echo "                If not provided, will create <input_image>_sgdk.png"
    echo ""
    echo "Notes:"
    echo "  - For TMX tilemaps with MAP_AUTO_PALETTE in resources, skip this script."
    echo "    Keep tileset images in full RGB; rescomp will split across up to 4 palettes."
    echo "  - Use this script mainly for single-palette assets (e.g., sprites)."
    echo ""
    echo "Examples:"
    echo "  $0 res/maps/tiles-export.png"
    echo "  $0 res/maps/tiles-export.png res/maps/tiles-export-sgdk.png"
    echo ""
    echo "Requirements:"
    echo "  - ImageMagick (magick command)"
    echo "  - Input image should be PNG, BMP, or other common format"
}

# Check if ImageMagick is available
check_imagemagick() {
    if ! command -v magick &> /dev/null; then
        print_error "ImageMagick (magick) is not installed or not in PATH"
        echo "Please install ImageMagick to use this script"
        exit 1
    fi
}

# Function to convert image to SGDK format
convert_to_sgdk_format() {
    local input_file="$1"
    local output_file="$2"
    
    print_status "Converting $input_file to SGDK format..."
    
    # Get image info
    local image_info=$(magick identify -format "%w %h %[colorspace] %[bit-depth]" "$input_file")
    local width=$(echo $image_info | cut -d' ' -f1)
    local height=$(echo $image_info | cut -d' ' -f2)
    local colorspace=$(echo $image_info | cut -d' ' -f3)
    local bit_depth=$(echo $image_info | cut -d' ' -f4)
    
    print_status "Image info: ${width}x${height}, ${colorspace}, ${bit_depth}-bit"
    
    # Check if image is already in the right format
    if [[ "$colorspace" == "sRGB" && "$bit_depth" == "8" ]]; then
        print_warning "Image appears to already be in RGB format"
        print_status "Converting to indexed color anyway for SGDK compatibility..."
    fi
    
    # Enforce 240px width to match SGDK tileset/map expectations
    if [[ "$width" -ne 240 ]]; then
        print_status "Resizing width to 240px (was ${width}px)"
    else
        print_status "Width already 240px; keeping as-is"
    fi
    
    # Convert to 4-bit indexed color (16 colors maximum) with high-quality dithering
    # Best for single-palette assets like sprites. Avoid using this for tilesets that
    # will be used with MAP_AUTO_PALETTE; keep those as truecolor.
    #
    # Option A (default): Floyd–Steinberg error diffusion with moderated strength
    # magick "$input_file" \
    #     -alpha off \
    #     -colorspace sRGB \
    #     -filter Point -resize 240x \
    #     -dither FloydSteinberg \
    #     -define dither:diffusion-amount=85% \
    #     -colors 16 \
    #     -type Palette \
    #     -define png:color-type=3 \
    #     -define png:bit-depth=4 \
    #     "$output_file"
    #
    # Option B (pixel-art alternative): ordered dithering (comment A, uncomment B)
    magick "$input_file" \
        -alpha off \
        -colorspace sRGB \
        -filter Point -resize 240x \
        -ordered-dither o8x8,16 \
        -type Palette \
        -define png:color-type=3 \
        -define png:bit-depth=4 \
        "$output_file"
    
    # Verify the conversion
    local output_info=$(magick identify -format "%w %h %[colorspace] %[bit-depth] %[colors]" "$output_file")
    local out_width=$(echo $output_info | cut -d' ' -f1)
    local out_height=$(echo $output_info | cut -d' ' -f2)
    local out_colorspace=$(echo $output_info | cut -d' ' -f3)
    local out_bit_depth=$(echo $output_info | cut -d' ' -f4)
    local out_colors=$(echo $output_info | cut -d' ' -f5)
    
    print_status "Output info: ${out_width}x${out_height}, ${out_colorspace}, ${out_bit_depth}-bit, ${out_colors} colors"
    
    if [[ "$out_bit_depth" == "4" && "$out_colors" -le 16 ]]; then
        print_success "Conversion successful! Image is now in 4-bit indexed color format"
        print_status "Output file: $output_file"
    else
        print_error "Conversion may not have worked as expected"
        print_warning "Expected: 4-bit depth, ≤16 colors"
        print_warning "Got: ${out_bit_depth}-bit depth, ${out_colors} colors"
    fi
}

# Function to create backup
create_backup() {
    local file="$1"
    local backup="${file}.backup.$(date +%Y%m%d_%H%M%S)"
    
    if [[ -f "$file" ]]; then
        print_status "Creating backup: $backup"
        cp "$file" "$backup"
    fi
}

# Main script logic
main() {
    # Check arguments
    if [[ $# -eq 0 ]]; then
        show_usage
        exit 1
    fi
    
    if [[ "$1" == "-h" || "$1" == "--help" ]]; then
        show_usage
        exit 0
    fi
    
    local input_file="$1"
    local output_file="$2"
    
    # Check if input file exists
    if [[ ! -f "$input_file" ]]; then
        print_error "Input file does not exist: $input_file"
        exit 1
    fi
    
    # Generate output filename if not provided
    if [[ -z "$output_file" ]]; then
        local base_name=$(basename "$input_file" | sed 's/\.[^.]*$//')
        local dir_name=$(dirname "$input_file")
        output_file="${dir_name}/${base_name}_sgdk.png"
    fi
    
    # Check ImageMagick
    check_imagemagick
    
    print_status "Starting SGDK image conversion..."
    print_status "Input: $input_file"
    print_status "Output: $output_file"
    
    # Create backup of output file if it exists
    if [[ -f "$output_file" ]]; then
        create_backup "$output_file"
    fi
    
    # Perform conversion
    convert_to_sgdk_format "$input_file" "$output_file"
    
    print_success "Conversion complete!"
    print_status "You can now use $output_file with SGDK rescomp"
}

# Run main function with all arguments
main "$@"
