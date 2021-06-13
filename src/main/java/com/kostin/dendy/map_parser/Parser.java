package com.kostin.dendy.map_parser;

import java.io.*;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class Parser {

    private String pathToMaps = Paths.get( "src/main/resources/maps/" ).toAbsolutePath().toString();

    public List<String> parseMapFile(int mapLVL) {
        List<String> elementsFromMap = new ArrayList<>();
        try {
            System.out.println(pathToMaps+"/");
            File mapFile = new File( Paths.get( "src/main/resources/maps/" + "LVL" + mapLVL + ".map" ).toAbsolutePath().toString() );
            BufferedReader reader = new BufferedReader( new FileReader( mapFile ) );
            Stream<String> lines = reader.lines();
            lines.forEach( line -> {
                String[] splitStrings = line.split( " " );
                for (String string : splitStrings) {
                    elementsFromMap.add( string );
                }
            } );
            reader.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return elementsFromMap;
    }


    public List<String> saveNewMapFile(List<String> elementsFromMap) {
        try {
            int mapLVL = new File(pathToMaps).listFiles().length;
            File mapFile = new File( Paths.get( "src/main/resources/maps/" + "LVL" + (mapLVL+1) + ".map" ).toAbsolutePath().toString() );
            BufferedWriter writer = new BufferedWriter( new FileWriter( mapFile ) );

            for (int i = 0; i<225; i+=15) {
                String strings="";
                if(i!=0)
                    writer.newLine();
                for (int j = 0; j<15; j++) {
                    String s = elementsFromMap.get( i + j );

                    if (j!=14) strings += (s + " ");
                    else       strings += s;

                }
                writer.write( strings );
            }

            System.out.println("Was save "+mapFile.getPath());

            writer.flush();
            writer.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return elementsFromMap;
    }

}
