package dev.blockwright.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnippetMappingsTest {
    @Test
    void reflectionMapsDeclaredFieldsAndInheritedOverloads(@TempDir Path temp) throws Exception {
        class Child extends probe.mappings.Game {}
        SnippetMappings names = new SnippetMappings(Files.writeString(temp.resolve("names"), """
            probe/mappings/Game f_1_ - ticks
            probe/mappings/Game m_1_ (I)I advance
            """));
        assertEquals("f_1_", names.reflect(probe.mappings.Game.class, "ticks", "-"));
        assertEquals("m_1_", names.reflect(Child.class, "advance", "(I)I"));
        assertEquals("advance", names.reflect(Child.class, "advance", "()I"));
        assertEquals("ticks", names.reflect(Child.class, "ticks", "-"));
    }

    @Test
    void compilesNamedModulesAndLinksTheirOverridesAndMethodReferencesInSrg(@TempDir Path temp) throws Throwable {
        Path table = Files.writeString(temp.resolve("names"), """
            probe/mappings/Game$Action m_2_ (I)I apply
            probe/mappings/Game f_1_ - ticks
            probe/mappings/Game m_1_ (I)I advance
            """);
        TaskCompiler compiler = new TaskCompiler(getClass().getClassLoader(), new SnippetMappings(table));
        compiler.load("first", Map.of("sample/Child.java", """
            package sample;
            public class Child extends probe.mappings.Game {
                @Override public int advance(int count) {
                    return super.advance(count) + 1;
                }
            }
            """));
        compiler.load("second", Map.of("sample/Calls.java", """
            package sample;
            public class Calls {
                public static int call(Child child) {
                    java.util.function.IntUnaryOperator fn = child::advance;
                    return probe.mappings.Game.invoke(fn::applyAsInt);
                }
            }
            """));
        assertEquals("40/42/43", compiler.task("""
            public class Task {
                public static Object run(dev.blockwright.api.Context ctx) {
                    var child = new sample.Child();
                    return child.ticks + "/" + probe.mappings.Game.dispatch(child) + "/" + sample.Calls.call(child);
                }
            }
            """).invoke(null));
    }
}
