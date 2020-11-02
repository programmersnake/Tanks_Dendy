package com.kostin.dendy.map_parser;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class Parser {

    private String urlToFolderWithMaps = ( this.getClass().getClassLoader().getResource( "maps/" ) ).getFile().replaceFirst( "/C", "C" ).replaceAll( "%20", " " );

    public List<String> parseMapFile(int mapLVL) {
        List<String> elementsFromMap = new ArrayList<>();
        try {
            File mapFile = new File( urlToFolderWithMaps +"LVL"+mapLVL+".map" );
            BufferedReader reader = new BufferedReader( new FileReader( mapFile ) );
            Stream<String> lines = reader.lines();
            lines.forEach( line -> {
                String[] splitStrings = line.split( " " );
                for (String string : splitStrings) {
                    elementsFromMap.add( string );
                }
            } );
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return elementsFromMap;
    }

}
