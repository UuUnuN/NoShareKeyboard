import com.noshare.keyboard.*;
import java.io.*;
import java.util.List;

// Standalone Android check using production Kotlin classes, dex and JNI, without installing an IME.
public class RimeCheck {
  public static void main(String[] args) throws Exception {
    NativeRime engine=NativeRime.INSTANCE;
    File dir=new File("/data/local/tmp");
    long start=System.nanoTime();
    if (!engine.prepare(new File(dir,"check"),file -> {
        try { return new FileInputStream(new File(dir,"test16/"+file)); }
        catch (IOException e) { throw new RuntimeException(e); }
    })) throw new AssertionError("prepare");
    System.out.println("ready ms="+(System.nanoTime()-start)/1000000);
    Session s=new Session(new Dictionary(new FileInputStream(new File(dir,"lexicon.bin")), new Personal()), null);
    int failures=0;
    for(String test:("a:a h:h w:我,我们 wo:我,我们 wom:我们 women:我们 wm:我们 ni:你,你好 nih:你好 nh:你好 zhon:中国,中文 zg:中国 haix:还行 nihao:你好 zhongguo:中国 zgr:中国人 nihaoshijie:你好世界 woxiangqubeijing:我想去北京 jintianwan:今天晚上").split(" ")){
      String code=test.split(":")[0];
      s.clear();
      for (char c:code.toCharArray()) s.letter(String.valueOf(c));
      long before=System.nanoTime();
      List<String> rows=engine.candidates(code);
      long micros=(System.nanoTime()-before)/1000;
      s.mergeRime$app_prototype(code,rows);
      StringBuilder top=new StringBuilder();
      for(Candidate c:s.getChoices().subList(0,Math.min(6,s.getChoices().size()))) top.append(c.getText()).append(" ");
      String actual=top.toString()+s.getLiteral().getText()+" ";
      for(String required:test.split(":")[1].split(",")) if(!(" "+actual).contains(" "+required+" ")) failures++;
      System.out.println(code+" => "+top+" us="+micros);
    }
    System.out.println("failures="+failures);
    if(failures!=0)throw new AssertionError();
  }
}
