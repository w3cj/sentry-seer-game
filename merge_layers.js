const fs = require('fs');
const { DOMParser, XMLSerializer } = require('xmldom');

/**
 * Merge layers in a TMX file
 * Merges layers 3->2 and then 2->1
 * @param {string} inputFile - Path to input TMX file
 * @param {string} outputFile - Path to output TMX file
 */
function mergeLayers(inputFile, outputFile) {
    try {
        // Read the TMX file
        const xmlContent = fs.readFileSync(inputFile, 'utf8');
        
        // Parse XML
        const parser = new DOMParser();
        const doc = parser.parseFromString(xmlContent, 'text/xml');
        
        // Get the map element
        const mapElement = doc.getElementsByTagName('map')[0];
        
        // Find layers 1, 2, and 3
        const layers = mapElement.getElementsByTagName('layer');
        let layer1 = null, layer2 = null, layer3 = null;
        
        for (let i = 0; i < layers.length; i++) {
            const layer = layers[i];
            const id = layer.getAttribute('id');
            
            if (id === '1') layer1 = layer;
            else if (id === '2') layer2 = layer;
            else if (id === '3') layer3 = layer;
        }
        
        if (!layer1 || !layer2 || !layer3) {
            throw new Error('Could not find all required layers (1, 2, 3)');
        }
        
        console.log('Found layers:');
        console.log(`- Layer 1 (${layer1.getAttribute('name')})`);
        console.log(`- Layer 2 (${layer2.getAttribute('name')})`);
        console.log(`- Layer 3 (${layer3.getAttribute('name')})`);
        
        // Get the data elements for each layer
        const data1 = layer1.getElementsByTagName('data')[0];
        const data2 = layer2.getElementsByTagName('data')[0];
        const data3 = layer3.getElementsByTagName('data')[0];
        
        // Parse CSV data
        const tiles1 = parseCSVData(data1.textContent);
        const tiles2 = parseCSVData(data2.textContent);
        const tiles3 = parseCSVData(data3.textContent);
        
        console.log(`Layer 1 has ${tiles1.length} tiles`);
        console.log(`Layer 2 has ${tiles2.length} tiles`);
        console.log(`Layer 3 has ${tiles3.length} tiles`);
        
        // Merge layers: 3->2 and then 2->1
        console.log('Merging layers...');
        
        // First merge: layer 3 into layer 2
        const merged2 = mergeTileArrays(tiles2, tiles3);
        console.log('Merged layer 3 into layer 2');
        
        // Second merge: layer 2 (now containing 3) into layer 1
        const finalMerged = mergeTileArrays(tiles1, merged2);
        console.log('Merged layer 2 into layer 1');
        
        // Update layer 1's data with the merged result
        data1.textContent = finalMerged.join(',');
        
        // Remove layers 2 and 3 from the map
        mapElement.removeChild(layer2);
        mapElement.removeChild(layer3);
        
        // Update layer 1's name to indicate it's merged
        layer1.setAttribute('name', 'MergedLayer');
        
        // Update the nextlayerid attribute
        const currentNextLayerId = parseInt(mapElement.getAttribute('nextlayerid'));
        mapElement.setAttribute('nextlayerid', (currentNextLayerId - 2).toString());
        
        // Serialize back to XML
        const serializer = new XMLSerializer();
        const outputXML = serializer.serializeToString(doc);
        
        // Write to output file
        fs.writeFileSync(outputFile, outputXML, 'utf8');
        
        console.log(`Successfully merged layers and saved to ${outputFile}`);
        console.log(`Original layers: ${layers.length}, Final layers: ${mapElement.getElementsByTagName('layer').length}`);
        
    } catch (error) {
        console.error('Error merging layers:', error.message);
        process.exit(1);
    }
}

/**
 * Parse CSV data from TMX data element
 * @param {string} csvData - CSV string from TMX data element
 * @returns {number[]} Array of tile IDs
 */
function parseCSVData(csvData) {
    return csvData
        .trim()
        .split(',')
        .map(tile => parseInt(tile) || 0);
}

/**
 * Merge two tile arrays, with tiles from source overwriting tiles in target
 * @param {number[]} target - Target tile array (base layer)
 * @param {number[]} source - Source tile array (overlay layer)
 * @returns {number[]} Merged tile array
 */
function mergeTileArrays(target, source) {
    if (target.length !== source.length) {
        throw new Error(`Tile arrays have different lengths: ${target.length} vs ${source.length}`);
    }
    
    const merged = [...target];
    
    for (let i = 0; i < source.length; i++) {
        // Only overwrite if source tile is not empty (not 0)
        if (source[i] !== 0) {
            merged[i] = source[i];
        }
    }
    
    return merged;
}

// Main execution
if (require.main === module) {
    const args = process.argv.slice(2);
    
    if (args.length !== 2) {
        console.log('Usage: node merge_layers.js <input_file> <output_file>');
        console.log('Example: node merge_layers.js res/maps/World.tmx res/maps/World_merged.tmx');
        process.exit(1);
    }
    
    const [inputFile, outputFile] = args;
    
    if (!fs.existsSync(inputFile)) {
        console.error(`Input file not found: ${inputFile}`);
        process.exit(1);
    }
    
    mergeLayers(inputFile, outputFile);
}

module.exports = { mergeLayers, parseCSVData, mergeTileArrays };
