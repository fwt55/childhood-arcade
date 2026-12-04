package org.childhood.arcade;
import org.json.JSONArray;
public final class CheatCodesCheck {
    public static void main(String[] args)throws Exception{
        for(String[] sample:new String[][]{{"nes","SXIOPO"},{"nes","0032:09"},{"gba","82000568 423F"},{"md","FFFE20:0009"},{"sfc","7E0DBF63"}})if(CheatCodes.validate(sample[0],new JSONArray().put(sample[1])).size()!=1)throw new AssertionError();
        for(String[] sample:new String[][]{{"arcade","0000:00"},{"gba","12345678 123"},{"nes","0000:0000"},{"sfc","../../"}}){try{CheatCodes.validate(sample[0],new JSONArray().put(sample[1]));throw new AssertionError();}catch(java.io.IOException expected){}}
        JSONArray huge=new JSONArray();for(int i=0;i<65;i++)huge.put("SXIOPO");try{CheatCodes.validate("nes",huge);throw new AssertionError();}catch(java.io.IOException expected){}
        System.out.println("PASS: core grammars, unsupported arcade, malformed and oversize requests");
    }
}
