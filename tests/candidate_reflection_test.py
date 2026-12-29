"""Host regression: compile the actual optional candidate helper."""
from clipboard_reflection_test import *

class CandidateTest(unittest.TestCase):
    def test_commit_wiring(self):
        source = (PRODUCTION / 'ModuleEntry.java').read_text(encoding='utf-8')
        image = source.split('private void deliver()', 1)[1].split('private void finishWrite', 1)[0]
        self.assertLess(image.index('inbound.committed(attempt)'), image.index('candidate.image('))
        commit = source.split('private void finishWrite', 1)[1].split('else if (inbound.committed(attempt)) {', 1)[1].split('\n        }', 1)[0]
        self.assertIn('String committedText = pendingText;', commit)
        self.assertIn('candidate.committed(committedText)', commit)
        self.assertLess(commit.index('String committedText'), commit.index('pendingText = null'))
        self.assertEqual(source.count('candidate.committed('), 1)
        self.assertIn('task -> main.post(task)', source)
        self.assertIn('() -> sharing() && sogouMode()', source)
        self.assertIn('catch (Exception | LinkageError failure)', commit)
        startup = source.split('void start(ClassLoader loader)', 1)[1].split('private void schedule', 1)[0]
        self.assertLess(startup.index('Sogou clipboard adapter unavailable'), startup.index('new SogouCandidate'))

    def test_actual_helper(self):
        self.run_layout('a', 'b9')

    def test_20_23_2(self):
        self.run_layout('b', 'c9')

    def test_20_23_3(self):
        self.run_layout('glide', 'd9')

    def run_layout(self, factory, notify):
        self.assertTrue((PRODUCTION / 'SogouCandidate.java').exists(), 'optional candidate bridge missing')
        sources = {
          'android/content/ClipData.java': 'package android.content; public final class ClipData {}',
          'com/sogou/bu/system/clipboard/a.java': 'package com.sogou.bu.system.clipboard; public interface a { boolean a(android.content.ClipData clip); }',
          'com/sogou/clipboard/interceptor/b.java': 'package com.sogou.clipboard.interceptor; public final class b implements com.sogou.bu.system.clipboard.a { public static int offers; public boolean a(android.content.ClipData clip){if(clip==null)throw new AssertionError();offers++;return true;} }',
          'io/github/libxposed/api/XposedModule.java': STUB,
          'com/sogou/clipboard/api/b.java': 'package com.sogou.clipboard.api; public interface b {}',
          'com/sogou/clipboard/api/d.java': 'package com.sogou.clipboard.api; public interface d { void b9(int type,int source,String text); }',
          'com/sohu/inputmethod/sogou/clipboard/c.java': 'package com.sohu.inputmethod.sogou.clipboard; public class c implements com.sogou.clipboard.api.b {}',
          'com/sogou/clipboard/candidate/a.java': '''package com.sogou.clipboard.candidate; public class a { public com.sogou.clipboard.api.b b; public long time; static final a INSTANCE=new a(); public static a h(){return INSTANCE;} public void u(long t){time=t;} public void a(com.sohu.inputmethod.sogou.clipboard.c v){b=v;} }''',
          'com/sogou/clipboard/candidate/b.java': '''package com.sogou.clipboard.candidate; public class b implements com.sogou.clipboard.api.d { public static java.util.List<String> shown=new java.util.ArrayList<>(); public void b9(int t,int s,String text){if(t!=1||s!=4)throw new AssertionError(); shown.add(text);} }''',
          'com/caverock/androidsvg/c.java': 'package com.caverock.androidsvg; public class c {public static com.sogou.clipboard.api.d a(){return new com.sogou.clipboard.candidate.b();}}',
          'local/kwikpaste/sogou/CandidateFixture.java': '''package local.kwikpaste.sogou;
import java.util.*; import io.github.libxposed.api.XposedModule;
public class CandidateFixture { public static void main(String[] args) throws Throwable {
 XposedModule module=new XposedModule(); ArrayDeque<Runnable> queue=new ArrayDeque<>(); boolean[] enabled={true};
 if(args.length>0){ try { new SogouCandidate(module,CandidateFixture.class.getClassLoader(),queue::add,()->123L,()->true,s->{}); throw new AssertionError("invalid contract accepted"); } catch(ReflectiveOperationException expected){if(!module.hooks.isEmpty())throw new AssertionError("partial hooks"); System.out.println("PASS rejected invalid contract without hooks");return;} }
 InboundReceipt receipt=new InboundReceipt(); receipt.received("receipt"); long attempt=receipt.begin(0);
 receipt.failed(attempt,0); if(receipt.committed(attempt))throw new AssertionError("late failed accepted");
 attempt=receipt.begin(1); if(!receipt.committed(attempt)||receipt.committed(attempt))throw new AssertionError("commit not once");
 SogouCandidate bridge=new SogouCandidate(module,CandidateFixture.class.getClassLoader(),queue::add,()->123L,()->enabled[0],s->{throw new AssertionError(s);});
 com.sogou.clipboard.candidate.a controller=com.sogou.clipboard.candidate.a.h();
 bridge.committed("old"); bridge.committed("latest"); while(!queue.isEmpty())queue.remove().run();
 if(!com.sogou.clipboard.candidate.b.shown.isEmpty())throw new AssertionError("unbound shown");
 java.lang.reflect.Method bind=controller.getClass().getDeclaredMethod("a",com.sohu.inputmethod.sogou.clipboard.c.class);
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(!com.sogou.clipboard.candidate.b.shown.equals(List.of("latest")))throw new AssertionError("latest replay");
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.candidate.b.shown.size()!=1)throw new AssertionError("resurrected");
 bridge.committed("bound"); while(!queue.isEmpty())queue.remove().run(); if(controller.time!=123L)throw new AssertionError("clock");
 controller.b=null; bridge.committed("stale"); while(!queue.isEmpty())queue.remove().run();
 module.call(com.sogou.clipboard.candidate.b.class.getDeclaredMethod("b9",int.class,int.class,String.class),new com.sogou.clipboard.candidate.b(),1,4,"native");
 while(!queue.isEmpty())queue.remove().run(); module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.candidate.b.shown.contains("stale"))throw new AssertionError("stale replay");
 controller.b=null; bridge.committed("disabled"); while(!queue.isEmpty())queue.remove().run(); enabled[0]=false;
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run(); enabled[0]=true;
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.candidate.b.shown.contains("disabled"))throw new AssertionError("gate retained");
 ImageCandidate local=new ImageCandidate(CandidateFixture.class.getClassLoader());
 SogouCandidate.ImageAction offer=()->local.offer(new android.content.ClipData());
 controller.b=null; bridge.committed("before-image"); bridge.image(offer); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.interceptor.b.offers!=0)throw new AssertionError("unbound image");
 for(int i=0;i<2;i++){module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();}
 if(com.sogou.clipboard.interceptor.b.offers!=1||com.sogou.clipboard.candidate.b.shown.contains("before-image"))throw new AssertionError("image replay");
 bridge.image(offer); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.interceptor.b.offers!=2)throw new AssertionError("live image");
 controller.b=null; bridge.image(offer); bridge.committed("after-image"); bridge.discardImage(); while(!queue.isEmpty())queue.remove().run();
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.interceptor.b.offers!=2||!com.sogou.clipboard.candidate.b.shown.contains("after-image"))throw new AssertionError("text supersedes image");
 controller.b=null; bridge.image(offer); bridge.discardImage(); while(!queue.isEmpty())queue.remove().run();
 module.call(bind,controller,new com.sohu.inputmethod.sogou.clipboard.c()); while(!queue.isEmpty())queue.remove().run();
 if(com.sogou.clipboard.interceptor.b.offers!=2)throw new AssertionError("discarded image");
 System.out.println("PASS text/native-image/bind-once/native-cancel/gate/clock/main-dispatch"); }}'''
        }
        factory_path = 'com/caverock/androidsvg/c.java'
        sources = {name: text.replace('b9', notify) for name, text in sources.items()}
        if factory == 'b':
            # 2682 reuses both old names for unrelated signatures.
            sources[factory_path] = sources[factory_path].replace('api.d a()', 'api.d b()').replace(
                'class c {', 'class c {public static void a(int x, boolean y){}')
            for name, getter in [('api/d.java', 'String b9();'),
                                 ('candidate/b.java', 'public String b9(){throw new AssertionError();}')]:
                key = 'com/sogou/clipboard/' + name
                sources[key] = sources[key].replace('{', '{' + getter, 1)
        if factory == 'glide':
            moved = sources[factory_path].replace('com.caverock.androidsvg', 'com.bumptech.glide.load.engine').replace('class c ', 'class g ')
            sources[factory_path] = 'package com.caverock.androidsvg; public class c {public static Object b(){return null;}}'
            factory_path = 'com/bumptech/glide/load/engine/g.java'
            sources[factory_path] = moved
        with tempfile.TemporaryDirectory(prefix='candidate-', dir=os.environ.get('TMPDIR')) as directory:
            base=Path(directory); paths=[]
            for name, text in sources.items():
                p=base/name; p.parent.mkdir(parents=True,exist_ok=True); p.write_text(text,encoding='utf-8'); paths.append(str(p))
            paths.extend(str(PRODUCTION/name) for name in ('SogouCandidate.java', 'InboundReceipt.java', 'ImageCandidate.java'))
            r=subprocess.run([JAVAC,'--release','17','-d',str(base/'classes'),*paths],capture_output=True,text=True)
            self.assertEqual(r.returncode,0,r.stdout+r.stderr)
            r=subprocess.run([JAVA,'-cp',str(base/'classes'),'local.kwikpaste.sogou.CandidateFixture'],capture_output=True,text=True)
            self.assertEqual(r.returncode,0,r.stdout+r.stderr); print(r.stdout.strip())
            contract_path=base/factory_path
            invalid = sources[factory_path].replace('static com.sogou.clipboard.api.d ', 'static Object ')
            if factory == 'b':
                invalid = sources[factory_path].replace('class c {', 'class c {public static com.sogou.clipboard.api.d other(){return null;}')
            contract_path.write_text(invalid,encoding='utf-8')
            r=subprocess.run([JAVAC,'--release','17','-d',str(base/'classes'),*paths],capture_output=True,text=True)
            self.assertEqual(r.returncode,0,r.stdout+r.stderr)
            r=subprocess.run([JAVA,'-cp',str(base/'classes'),'local.kwikpaste.sogou.CandidateFixture','reject'],capture_output=True,text=True)
            self.assertEqual(r.returncode,0,r.stdout+r.stderr); print(r.stdout.strip())

if __name__=='__main__': unittest.main(verbosity=2)
