package org.childhood.arcade;
import java.io.*;import java.nio.file.*;import org.json.*;
public class LooseGameFormatCheck {
 static void ok(boolean value,String message){if(!value)throw new AssertionError(message);}
 static void bad(String name,byte[] head,long bytes)throws Exception{try{LooseGameImporter.platform(name,head,bytes);throw new AssertionError("accepted "+name);}catch(IOException expected){}}
 public static void main(String[] args)throws Exception {
  byte[] nes=new byte[512];nes[0]=78;nes[1]=69;nes[2]=83;nes[3]=26;nes[4]=1;
  ok(LooseGameImporter.platform("游戏.NES",nes,16400).equals("nes"),"NES signature");bad("fake.nes",new byte[512],16400);bad("large.nes",nes,8388609);
  byte[] gba=new byte[512];gba[0xbd]=(byte)0xe7;ok(LooseGameImporter.platform("游戏.GBA",gba,1024).equals("gba"),"GBA checksum");gba[0xbd]=0;bad("broken.gba",gba,1024);
  byte[] patched=new byte[512];byte[] logo=java.util.Base64.getDecoder().decode("JP+uUWmaoiE9hIIKhOQJrREki5jAgX8ho1K+GZMJziAQRkpK+Ccx7FjH6DOC486/hfTflM5LCcGUVorAE3Kn/J+ETXOjypphWJejJ/wDmHYjHcdhAwSuVr84hABApw79/1L+A2+VMPGX+8CFYNaAJaljvgMBTjji+aI0/7s+A0R4AJDLiBE6lGXAfGOH8Dyv1iXkizgKrHIh1PgH");System.arraycopy(logo,0,patched,4,logo.length);patched[0xb2]=(byte)0x96;
  ok(LooseGameImporter.platform("user-hack.gba",patched,1024).equals("gba"),"patched GBA with complete logo, checksum stale");patched[100]^=1;bad("fake-logo.gba",patched,1024);patched[100]^=1;patched[0xb2]=0;bad("missing-marker.gba",patched,1024);
  byte[] md=new byte[512];md[256]=83;md[257]=69;md[258]=71;md[259]=65;ok(LooseGameImporter.platform("自选.bin",md,4096).equals("md"),"MD SEGA header");bad("random.bin",new byte[512],4096);
  ok(LooseGameImporter.platform("游戏.sfc",new byte[512],32768).equals("sfc"),"SFC aligned");ok(LooseGameImporter.platform("游戏.smc",new byte[512],33280).equals("sfc"),"SMC header retained");bad("broken.sfc",new byte[512],123);bad("unsupported.n64",new byte[512],32768);
  File home=Files.createTempDirectory("loose-format-").toFile();JSONObject template=new JSONObject().put("id","template").put("hash","a000000000000000000000000000000000000000000000000000000000000000").put("path","roms/template.nes").put("system","nes").put("title","template").put("bytes",16400).put("group","old-family").put("bios","old-bios.bin").put("dependencies",new JSONArray());HallResources r=new HallResources(home,new JSONArray().put(template));LooseGameImporter importer=new LooseGameImporter(null,r);File raw=new File(home,"raw.nes");byte[] complete=new byte[16400];System.arraycopy(nes,0,complete,0,512);Files.write(raw.toPath(),complete);JSONObject game=importer.gameFor("我的游戏.nes",raw);ok(game.getString("title").equals("我的游戏"),"filename title");ok(game.getString("hash").equals(HallUpdates.fileDigest(raw)),"full content identity");ok(!game.has("group")&&!game.has("bios")&&!game.has("dependencies"),"template relationships leaked");ok(game.getString("path").matches("roms/user-[a-f0-9]{24}\\.nes"),"normalized path");
  File unknown=new File(home,"unknown.zip");Files.write(unknown.toPath(),new byte[600]);try{importer.gameFor("unknown.zip",unknown);throw new AssertionError("unverified arcade accepted");}catch(IOException expected){ok(expected.getMessage().contains("街机"),"arcade compatibility message");}
  System.out.println("PASS: NES/GBA/MD/SFC identification, corrupt/unsupported rejection, normalized imports, full hash identity, isolated metadata, invalid ZIP rejection");
 }
}
