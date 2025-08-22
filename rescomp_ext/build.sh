#!/bin/bash

# Build script for ResComp extension
# This script compiles the custom COLLISION_TILEMAP extension

echo "Building ResComp extension..."

# Create build directory
mkdir -p build

# Set classpath to include SGDK ResComp JAR files
SGDK_PATH="/Users/cj/build/SGDK"
CLASSPATH="$SGDK_PATH/bin/rescomp.jar:$SGDK_PATH/bin/apj.jar:$SGDK_PATH/bin/lz4w.jar"

# Compile Java files
echo "Compiling Java files..."
javac -cp "$CLASSPATH" -d build src/sgdk/rescomp/extension/*.java

if [ $? -eq 0 ]; then
    echo "Compilation successful!"
    
    # Create JAR file
    echo "Creating JAR file..."
    cd build
    jar cf ../rescomp_ext.jar sgdk/rescomp/extension/*.class
    cd ..
    
    echo "Extension built successfully: rescomp_ext.jar"
    
    # Copy to res/ directory
    echo "Copying to res/ directory..."
    cp rescomp_ext.jar ../res/
    
    if [ $? -eq 0 ]; then
        echo "Extension installed successfully in res/ directory!"
        echo "You can now use MAP_AUTO_PALETTE resources."
    else
        echo "Failed to copy to res/ directory!"
        exit 1
    fi
else
    echo "Compilation failed!"
    exit 1
fi
