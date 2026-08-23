import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Applies the Near-Reality bank-interface compatibility fix to Bank Organizer 1.0.0.
 *
 * <p>The upstream plugin uses bank group 12, child 17 for the Swap/Insert control.
 * The current interface exposes that control at group 12, child 23
 * (InterfaceID.Bankmain.SWAP_INSERT / 0x000c_0017).</p>
 */
public final class BankOrganizerCompatibilityPatcher
{
    private static final String ACTUATOR_CLASS =
        "net/runelite/client/plugins/microbot/bankorganizer/BankActuator.class";
    private static final String PLUGIN_CLASS =
        "net/runelite/client/plugins/microbot/bankorganizer/BankOrganizerPlugin.class";
    private static final String PLUGIN_DESCRIPTOR =
        "Lnet/runelite/client/plugins/PluginDescriptor;";

    private static final String OLD_VERSION = "1.0.0";
    private static final String NEW_VERSION = "1.0.1";
    private static final int BANK_GROUP_ID = 12;
    private static final int OLD_INSERT_CHILD_ID = 17;
    private static final int NEW_INSERT_CHILD_ID = 23;

    private BankOrganizerCompatibilityPatcher()
    {
    }

    public static void main(String[] args) throws Exception
    {
        if (args.length != 2)
        {
            throw new IllegalArgumentException(
                "Usage: BankOrganizerCompatibilityPatcher <input.jar> <output.jar>");
        }

        Path input = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        if (input.equals(output))
        {
            throw new IllegalArgumentException("Input and output JARs must be different paths.");
        }
        if (!Files.isRegularFile(input))
        {
            throw new IllegalArgumentException("Input JAR does not exist: " + input);
        }

        Path outputParent = output.getParent();
        if (outputParent != null)
        {
            Files.createDirectories(outputParent);
        }

        Path temporary = Files.createTempFile(outputParent, "bank-organizer-", ".jar.tmp");
        AtomicInteger actuatorFieldPatches = new AtomicInteger();
        AtomicInteger actuatorInstructionPatches = new AtomicInteger();
        AtomicInteger versionFieldPatches = new AtomicInteger();
        AtomicInteger versionAnnotationPatches = new AtomicInteger();

        try
        {
            writePatchedJar(
                input,
                temporary,
                actuatorFieldPatches,
                actuatorInstructionPatches,
                versionFieldPatches,
                versionAnnotationPatches);

            requireCount("Insert child field", actuatorFieldPatches.get(), 1);
            requireCount("Insert-mode click instruction", actuatorInstructionPatches.get(), 1);
            requireCount("Plugin version field", versionFieldPatches.get(), 1);
            requireCount("Plugin descriptor version", versionAnnotationPatches.get(), 1);

            Files.move(
                temporary,
                output,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }

        System.out.println("Patched Bank Organizer " + OLD_VERSION + " -> " + NEW_VERSION);
        System.out.println(
            "Bank Insert control: (" + BANK_GROUP_ID + ", " + OLD_INSERT_CHILD_ID
                + ") -> (" + BANK_GROUP_ID + ", " + NEW_INSERT_CHILD_ID + ")");
        System.out.println("Output: " + output);
    }

    private static void writePatchedJar(
        Path input,
        Path output,
        AtomicInteger actuatorFieldPatches,
        AtomicInteger actuatorInstructionPatches,
        AtomicInteger versionFieldPatches,
        AtomicInteger versionAnnotationPatches) throws IOException
    {
        boolean foundActuator = false;
        boolean foundPlugin = false;

        try (InputStream fileInput = Files.newInputStream(input);
             ZipInputStream jarInput = new ZipInputStream(fileInput);
             OutputStream fileOutput = Files.newOutputStream(output);
             ZipOutputStream jarOutput = new ZipOutputStream(fileOutput))
        {
            ZipEntry entry;
            while ((entry = jarInput.getNextEntry()) != null)
            {
                String name = entry.getName();
                byte[] contents = jarInput.readAllBytes();

                if (ACTUATOR_CLASS.equals(name))
                {
                    foundActuator = true;
                    contents = patchActuator(
                        contents,
                        actuatorFieldPatches,
                        actuatorInstructionPatches);
                }
                else if (PLUGIN_CLASS.equals(name))
                {
                    foundPlugin = true;
                    contents = patchPluginVersion(
                        contents,
                        versionFieldPatches,
                        versionAnnotationPatches);
                }

                ZipEntry outputEntry = new ZipEntry(name);
                outputEntry.setTime(entry.getTime());
                jarOutput.putNextEntry(outputEntry);
                if (!entry.isDirectory())
                {
                    jarOutput.write(contents);
                }
                jarOutput.closeEntry();
            }
        }

        if (!foundActuator || !foundPlugin)
        {
            throw new IllegalStateException(
                "Input is not the expected Bank Organizer JAR (actuator="
                    + foundActuator + ", plugin=" + foundPlugin + ").");
        }
    }

    private static byte[] patchActuator(
        byte[] classBytes,
        AtomicInteger fieldPatches,
        AtomicInteger instructionPatches)
    {
        ClassReader reader = new ClassReader(classBytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer)
        {
            @Override
            public FieldVisitor visitField(
                int access,
                String name,
                String descriptor,
                String signature,
                Object value)
            {
                if ("BANK_INSERT_BUTTON_CHILD_ID".equals(name)
                    && Integer.valueOf(OLD_INSERT_CHILD_ID).equals(value))
                {
                    value = NEW_INSERT_CHILD_ID;
                    fieldPatches.incrementAndGet();
                }
                return super.visitField(access, name, descriptor, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(
                int access,
                String name,
                String descriptor,
                String signature,
                String[] exceptions)
            {
                MethodVisitor delegate =
                    super.visitMethod(access, name, descriptor, signature, exceptions);
                if (!"ensureBankInsertMode".equals(name))
                {
                    return delegate;
                }

                return new MethodVisitor(Opcodes.ASM9, delegate)
                {
                    private boolean previousWasBankGroup;

                    @Override
                    public void visitIntInsn(int opcode, int operand)
                    {
                        if (opcode == Opcodes.BIPUSH
                            && previousWasBankGroup
                            && operand == OLD_INSERT_CHILD_ID)
                        {
                            operand = NEW_INSERT_CHILD_ID;
                            instructionPatches.incrementAndGet();
                        }

                        previousWasBankGroup =
                            opcode == Opcodes.BIPUSH && operand == BANK_GROUP_ID;
                        super.visitIntInsn(opcode, operand);
                    }

                    @Override
                    public void visitInsn(int opcode)
                    {
                        previousWasBankGroup = false;
                        super.visitInsn(opcode);
                    }

                    @Override
                    public void visitVarInsn(int opcode, int varIndex)
                    {
                        previousWasBankGroup = false;
                        super.visitVarInsn(opcode, varIndex);
                    }

                    @Override
                    public void visitMethodInsn(
                        int opcode,
                        String owner,
                        String methodName,
                        String methodDescriptor,
                        boolean isInterface)
                    {
                        previousWasBankGroup = false;
                        super.visitMethodInsn(
                            opcode,
                            owner,
                            methodName,
                            methodDescriptor,
                            isInterface);
                    }
                };
            }
        };
        reader.accept(visitor, 0);
        return writer.toByteArray();
    }

    private static byte[] patchPluginVersion(
        byte[] classBytes,
        AtomicInteger fieldPatches,
        AtomicInteger annotationPatches)
    {
        ClassReader reader = new ClassReader(classBytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer)
        {
            @Override
            public FieldVisitor visitField(
                int access,
                String name,
                String descriptor,
                String signature,
                Object value)
            {
                if ("version".equals(name) && OLD_VERSION.equals(value))
                {
                    value = NEW_VERSION;
                    fieldPatches.incrementAndGet();
                }
                return super.visitField(access, name, descriptor, signature, value);
            }

            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible)
            {
                AnnotationVisitor delegate = super.visitAnnotation(descriptor, visible);
                if (!PLUGIN_DESCRIPTOR.equals(descriptor))
                {
                    return delegate;
                }

                return new AnnotationVisitor(Opcodes.ASM9, delegate)
                {
                    @Override
                    public void visit(String name, Object value)
                    {
                        if ("version".equals(name) && OLD_VERSION.equals(value))
                        {
                            value = NEW_VERSION;
                            annotationPatches.incrementAndGet();
                        }
                        super.visit(name, value);
                    }
                };
            }
        };
        reader.accept(visitor, 0);
        return writer.toByteArray();
    }

    private static void requireCount(String description, int actual, int expected)
    {
        if (actual != expected)
        {
            throw new IllegalStateException(
                description + " patch count was " + actual + "; expected " + expected + ".");
        }
    }
}
