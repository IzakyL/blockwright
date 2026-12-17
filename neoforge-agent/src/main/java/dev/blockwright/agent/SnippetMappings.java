package dev.blockwright.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.MethodRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Forge 1.20.1 keeps class names but renames members in production. Read class headers lazily,
 * without loading or initializing game classes (including client-only types on a server).
 */
public final class SnippetMappings {
    private record Member(String owner, String name, String descriptor) {}

    private final Map<Member, String> runtime = new HashMap<>();
    private final Map<String, String> named = new HashMap<>();

    private static final class Active {
        static final SnippetMappings INSTANCE = load();
    }

    static SnippetMappings configured() {
        return Active.INSTANCE;
    }

    public static String sourceName(String runtimeName) {
        SnippetMappings mappings = configured();
        return mappings == null ? runtimeName : mappings.named.getOrDefault(runtimeName, runtimeName);
    }

    public static String runtimeName(Class<?> owner, String name, String descriptor) {
        SnippetMappings mappings = configured();
        if (mappings == null) return name;
        return mappings.reflect(owner, name, descriptor);
    }

    String reflect(Class<?> owner, String name, String descriptor) {
        if (descriptor.equals("-")) {
            return runtime.getOrDefault(new Member(Type.getInternalName(owner), name, descriptor), name);
        }
        RuntimeNames names = new RuntimeNames(Map.of(), owner.getClassLoader());
        return names.mapMethodName(Type.getInternalName(owner), name, descriptor);
    }

    private static SnippetMappings load() {
        String path = System.getProperty("blockwright.mappings");
        if (path == null) return null;
        try {
            return new SnippetMappings(Path.of(path));
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot read snippet mappings at " + path, error);
        }
    }

    SnippetMappings(Path path) throws IOException {
        try (BufferedReader input = Files.newBufferedReader(path)) {
            String line;
            while ((line = input.readLine()) != null) {
                String[] parts = line.split("\\s+");
                if (parts.length != 4) throw new IOException("Invalid snippet mapping: " + line);
                // SRG ids are global: a mod overriding a mapped method inherits its id.
                named.put(parts[1], parts[3]);
                runtime.put(new Member(parts[0], parts[3], parts[2]), parts[1]);
            }
        }
        if (runtime.isEmpty()) throw new IOException("Empty snippet mappings");
    }

    private final Remapper declarations = new Remapper() {
        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            return named.getOrDefault(name, name);
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            return named.getOrDefault(name, name);
        }
    };

    byte[] toNamed(byte[] bytes) {
        // javac only consumes signatures, annotations and constants, never method bodies.
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(bytes).accept(new ClassRemapper(writer, declarations), ClassReader.SKIP_CODE);
        return writer.toByteArray();
    }

    Map<String, byte[]> toRuntime(Map<String, byte[]> classes, Map<String, byte[]> visible, ClassLoader loader) {
        RuntimeNames names = new RuntimeNames(visible, loader);
        Map<String, byte[]> result = new HashMap<>();
        classes.forEach((name, bytes) -> {
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(bytes).accept(new ClassRemapper(writer, names) {
                @Override
                protected MethodVisitor createMethodRemapper(MethodVisitor visitor) {
                    return new MethodRemapper(Opcodes.ASM9, visitor, names) {
                        @Override
                        public void visitInvokeDynamicInsn(String method, String descriptor, Handle bootstrap, Object... args) {
                            // ASM remaps implementation handles, but the SAM name is the call-site name.
                            if (bootstrap.getOwner().equals("java/lang/invoke/LambdaMetafactory")
                                && args.length > 0 && args[0] instanceof Type sam) {
                                String target = Type.getReturnType(descriptor).getInternalName();
                                method = names.mapMethodName(target, method, sam.getDescriptor());
                            }
                            super.visitInvokeDynamicInsn(method, descriptor, bootstrap, args);
                        }
                    };
                }
            }, 0);
            result.put(name, writer.toByteArray());
        });
        return result;
    }

    private final class RuntimeNames extends Remapper {
        private final Map<String, byte[]> visible;
        private final ClassLoader loader;
        private final Map<String, List<String>> parents = new HashMap<>();

        RuntimeNames(Map<String, byte[]> visible, ClassLoader loader) {
            this.visible = visible;
            this.loader = loader;
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            return resolve(owner, name, "-", new HashSet<>());
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            if (name.startsWith("<")) return name;
            return resolve(owner, name, descriptor, new HashSet<>());
        }

        private String resolve(String owner, String name, String descriptor, Set<String> visited) {
            if (owner.startsWith("java/") || owner.startsWith("[") || !visited.add(owner)) return name;
            String id = runtime.get(new Member(owner, name, descriptor));
            if (id != null) return id;
            List<String> hierarchy = parents.computeIfAbsent(owner, this::readParents);
            // Forge names record accessors with their component's f_ ID instead of an m_ ID.
            if (descriptor.startsWith("()") && hierarchy.contains("java/lang/Record")) {
                String accessor = runtime.get(new Member(owner, name, "-"));
                if (accessor != null) return accessor;
            }
            for (String parent : hierarchy) {
                String inherited = resolve(parent, name, descriptor, visited);
                if (!inherited.equals(name)) return inherited;
            }
            return name;
        }

        private List<String> readParents(String owner) {
            byte[] bytes = visible.get(owner.replace('/', '.'));
            if (bytes == null) {
                if (loader == null) return List.of();
                try (InputStream stream = loader.getResourceAsStream(owner + ".class")) {
                    if (stream == null) return List.of();
                    bytes = stream.readAllBytes();
                } catch (IOException error) {
                    throw new UncheckedIOException("Cannot read hierarchy for " + owner, error);
                }
            }
            ClassReader reader = new ClassReader(bytes);
            List<String> hierarchy = new ArrayList<>();
            if (reader.getSuperName() != null) hierarchy.add(reader.getSuperName());
            hierarchy.addAll(List.of(reader.getInterfaces()));
            return hierarchy;
        }
    }
}
