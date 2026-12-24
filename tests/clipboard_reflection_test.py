"""Compile and execute the production adapter, without Android or a device.
Run: python tests/clipboard_reflection_test.py
Requires JDK 21; temporary files use TMPDIR when it is set.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]


def java_tool(name):
    home = os.environ.get('JAVA_HOME')
    if home:
        executable = Path(home) / 'bin' / (name + ('.exe' if os.name == 'nt' else ''))
        if executable.is_file():
            return str(executable)
        raise RuntimeError(f'{name} not found under JAVA_HOME; use a JDK 21 installation')
    executable = shutil.which(name)
    if executable:
        return executable
    raise RuntimeError(f'{name} not found; set JAVA_HOME to a JDK 21 installation')


JAVAC = java_tool('javac')
JAVA = java_tool('java')
PRODUCTION = ROOT / 'app/src/main/java/local/kwikpaste/sogou'

STUB = '''package io.github.libxposed.api;
import java.lang.reflect.*;
import java.util.*;
public class XposedModule {
 public enum ExceptionMode { PROTECTIVE }
 public final Map<Method, Interceptor> hooks = new LinkedHashMap<>();
 public Builder hook(Method m) { hooks.put(m, null); return new Builder(m); }
 public interface Interceptor { Object apply(Chain chain) throws Throwable; }
 public class Builder {
  final Method m; Builder(Method m) { this.m=m; }
  public Builder setId(String id) { return this; }
  public Builder setExceptionMode(ExceptionMode mode) { return this; }
  public void intercept(Interceptor callback) { hooks.put(m, callback); }
 }
 public class Chain {
  final Method m; final Object target; final Object[] args;
  Chain(Method m,Object target,Object[] args) {this.m=m;this.target=target;this.args=args;}
  public Object getArg(int i) { return args[i]; }
  public Object getThisObject() { return target; }
  public Object proceed() throws Throwable { return proceed(args); }
  public Object proceed(Object[] values) throws Throwable {
   try {return m.invoke(target,values);} catch(InvocationTargetException e) {throw e.getCause();}
  }
 }
 public Object call(Method m,Object target,Object... args) throws Throwable {
  return hooks.get(m).apply(new Chain(m,target,args));
 }
}'''

DRIVER = '''package local.kwikpaste.sogou;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.*;
import java.util.*;
public class ClipboardReflectionFixture {
 public static void main(String[] args) throws Throwable {
  XposedModule module = new XposedModule();
  List<String> captured = new ArrayList<>();
  SogouClipboard adapter;
  try { adapter = new SogouClipboard(module, ClipboardReflectionFixture.class.getClassLoader(), ()->true, captured::add); }
  catch (ReflectiveOperationException e) {
   if (!module.hooks.isEmpty()) throw new AssertionError("contract failure installed hooks", e);
   if (args[0].equals("reject")) {System.out.println("PASS rejected; hooks=0"); return;}
   throw new AssertionError("compatible repository should resolve: " + args[0], e);
  }
  if (args[0].equals("reject")) throw new AssertionError("incompatible contract accepted; hooks="+module.hooks.size());
  if (module.hooks.size()!=3) throw new AssertionError("expected exactly three hooks");
  Class<?> repo=Class.forName("com.sogou.clipboard.repository.utils."+args[0]);
  if (!adapter.repositoryClassName().equals(repo.getName())) throw new AssertionError("wrong adapter diagnostic");
  Class<?> cb=Class.forName("com.sogou.clipboard.api.a");
  Method insert=repo.getDeclaredMethod("z",String.class,cb);
  if (!module.hooks.containsKey(insert)) throw new AssertionError("wrong repository hooked");
  Object singleton=repo.getDeclaredMethod("y").invoke(null);
  module.call(insert,singleton,"local",null);
  if (!captured.equals(List.of("local"))) throw new AssertionError("local completion lost");
  List<Boolean> results=new ArrayList<>();
  adapter.put("remote",results::add);
  if (!results.equals(List.of(true))) throw new AssertionError("remote completion lost");
  if (!repo.getField("last").get(null).equals("remote")) throw new AssertionError("wrong write");
  Class<?> panel=Class.forName("com.sogou.clipboard.viewmodel.ClipboardViewModel");
  Object instance=panel.getConstructor().newInstance();
  module.call(panel.getDeclaredMethod("v"),instance);
  adapter.put("with-panel",results::add);
  if (panel.getField("completed").getInt(null)!=1) throw new AssertionError("panel delegate lost");
  module.call(panel.getDeclaredMethod("x"),instance);
  adapter.put("closed-panel",results::add);
  if (panel.getField("completed").getInt(null)!=1) throw new AssertionError("closed panel retained");
  System.out.println("PASS repository="+repo.getName()+"; hooks=3; insert/completion/panel OK");
 }
}'''

CALLBACK = '''package com.sogou.clipboard.api;
public interface a { void a(int code); void b(com.sogou.clipboard.api.bean.a item); void c(int code,java.util.List items); }'''
PANEL = '''package com.sogou.clipboard.viewmodel;
public class ClipboardViewModel {
 public static int completed;
 public com.sogou.clipboard.api.a e = new com.sogou.clipboard.api.a() {
  public void a(int n) {} public void b(com.sogou.clipboard.api.bean.a item) { completed++; }
  public void c(int n,java.util.List list) {}
 };
 public void v() {} public void x() {}
}'''


def repository(name):
    return '''package com.sogou.clipboard.repository.utils;
public class NAME {
 public static String last;
 public static NAME y() { return new NAME(); }
 public void z(String text,com.sogou.clipboard.api.a callback) {
  last=text; if(callback!=null) callback.b(new com.sogou.clipboard.api.bean.a());
 }
}'''.replace('NAME', name)


class ClipboardReflectionTest(unittest.TestCase):
    def run_fixture(self, repositories, expected, callback=CALLBACK, panel=PANEL):
        with tempfile.TemporaryDirectory(prefix='sogou-contract-', dir=os.environ.get('TMPDIR')) as directory:
            base = Path(directory)
            sources = {
                'io/github/libxposed/api/XposedModule.java': STUB,
                'local/kwikpaste/sogou/ClipboardReflectionFixture.java': DRIVER,
                'com/sogou/clipboard/api/a.java': callback,
                'com/sogou/clipboard/api/bean/a.java': 'package com.sogou.clipboard.api.bean; public class a {}',
                'com/sogou/clipboard/viewmodel/ClipboardViewModel.java': panel,
            }
            sources.update({f'com/sogou/clipboard/repository/utils/{name}.java': source
                            for name, source in repositories.items()})
            paths = []
            for name, content in sources.items():
                path = base / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content, encoding='utf-8')
                paths.append(str(path))
            paths += [str(PRODUCTION / name) for name in ('SogouClipboard.java', 'ClipboardRules.java')]
            compile_result = subprocess.run([JAVAC, '--release', '17', '-d', str(base / 'classes'), *paths], capture_output=True, text=True)
            self.assertEqual(compile_result.returncode, 0, compile_result.stdout + compile_result.stderr)
            result = subprocess.run([JAVA, '-cp', str(base / 'classes'), 'local.kwikpaste.sogou.ClipboardReflectionFixture', expected], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            print(result.stdout.strip(), flush=True)

    def test_old_j(self):
        self.run_fixture({'j': repository('j')}, 'j')

    def test_new_i_with_invalid_j_decoy(self):
        self.run_fixture({'i': repository('i'), 'j': 'package com.sogou.clipboard.repository.utils; public class j { public void g() {} public void h() {} public void i() {} }'}, 'i')


    def test_all_repositories_incompatible_install_no_hooks(self):
        self.run_fixture({'j': repository('j').replace('public static j y()', 'public j y()'),
                          'i': repository('i').replace('public static i y()', 'public static Object y()')}, 'reject')

    def test_repository_shape_mismatch_falls_back(self):
        for old in [repository('j').replace('public static j y()', 'public j y()'),
                    repository('j').replace('public static j y()', 'public static Object y()'),
                    repository('j').replace('public void z(', 'public static void z(')]:
            with self.subTest(old=old):
                self.run_fixture({'j': old, 'i': repository('i')}, 'i')

    def test_panel_item_and_insert_contracts_fail_closed(self):
        panels = [PANEL.replace('public com.sogou.clipboard.api.a e', 'public static com.sogou.clipboard.api.a e'),
                  PANEL.replace('public com.sogou.clipboard.api.a e', 'public Object e'),
                  PANEL.replace('public void v()', 'public static void v()'),
                  PANEL.replace('public void x() {}', 'public int x() {return 0;}'),
                  PANEL.replace('public void x()', 'public void missing()')]
        for panel in panels:
            with self.subTest(panel=panel):
                self.run_fixture({'j': repository('j'), 'i': repository('i')}, 'reject', panel=panel)
        nonvoid_insert = repository('j').replace('public void z(', 'public int z(').replace(
            'callback.b(new com.sogou.clipboard.api.bean.a());',
            'callback.b(new com.sogou.clipboard.api.bean.a()); return 0;')
        self.run_fixture({'j': nonvoid_insert}, 'reject')
        # A differently typed completion is not b(bean.a), even when the name matches.
        self.run_fixture({'j': repository('j')}, 'reject',
                         callback=CALLBACK.replace('b(com.sogou.clipboard.api.bean.a item)', 'b(Object item)'),
                         panel=PANEL.replace('b(com.sogou.clipboard.api.bean.a item)', 'b(Object item)'))

    def test_new_i_without_j(self):
        self.run_fixture({'i': repository('i')}, 'i')

    def test_both_missing_install_no_hooks(self):
        self.run_fixture({}, 'reject')

    def test_invalid_callback_contract_installs_no_hooks(self):
        # b(bean.a) alone is insufficient: proxy must implement a(int)/c(int,List) too.
        for bad in [CALLBACK.replace('void a(int code);', ''),
                    CALLBACK.replace('void c(int code,java.util.List items);', ''),
                    CALLBACK.replace('void a(int code);', 'static void a(int code) {}'),
                    CALLBACK.replace('void c(int code,java.util.List items);', 'int c(int code,java.util.List items);')]:
            # Remove panel implementation dependency so malformed interfaces still compile.
            panel = 'package com.sogou.clipboard.viewmodel; public class ClipboardViewModel { public com.sogou.clipboard.api.a e; public static int completed; public void v() {} public void x() {} }'
            with self.subTest(callback=bad):
                self.run_fixture({'j': repository('j'), 'i': repository('i')}, 'reject', callback=bad, panel=panel)


if __name__ == '__main__':
    unittest.main(verbosity=2)
