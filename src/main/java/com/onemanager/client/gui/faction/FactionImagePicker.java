package com.onemanager.client.gui.faction;

import com.onemanager.OneManager;
import com.onemanager.faction.FactionLogoStorage;
import net.minecraft.client.Minecraft;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Opens an OS native file picker asynchronously (without blocking the OpenGL render thread),
 * reads the selected image, scales it proportionally into a square PNG <= 64 KB, and returns it
 * on the Minecraft client thread.
 */
public final class FactionImagePicker {
    private static final AtomicBoolean PICKER_OPEN = new AtomicBoolean(false);

    private FactionImagePicker() {}

    public static void pickImageAsync(Consumer<byte[]> onSuccess, Consumer<String> onError) {
        if (!PICKER_OPEN.compareAndSet(false, true)) {
            if (onError != null) {
                onError.accept("Окно выбора файла уже открыто.");
            }
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                Path selected = openOsFileDialog();
                if (selected == null) {
                    return;
                }
                byte[] pngBytes = processImageFile(selected);
                Minecraft.getInstance().execute(() -> {
                    if (onSuccess != null) {
                        onSuccess.accept(pngBytes);
                    }
                });
            } catch (Exception e) {
                OneManager.LOGGER.error("Failed to pick/process faction logo image", e);
                String msg = e.getMessage() != null ? e.getMessage() : "Не удалось загрузить изображение";
                Minecraft.getInstance().execute(() -> {
                    if (onError != null) {
                        onError.accept(msg);
                    }
                });
            } finally {
                PICKER_OPEN.set(false);
            }
        });
    }

    public static byte[] processImageFile(Path file) throws Exception {
        if (file == null || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Файл не найден.");
        }
        BufferedImage src = ImageIO.read(file.toFile());
        if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
            throw new IllegalArgumentException("Выбранный файл не является поддерживаемым изображением (PNG/JPG).");
        }

        int[] targetSizes = {128, 96, 64, 48};
        for (int size : targetSizes) {
            byte[] encoded = scaleSquarePng(src, size);
            if (encoded.length <= FactionLogoStorage.MAX_LOGO_BYTES) {
                return encoded;
            }
        }
        throw new IllegalArgumentException("Изображение слишком тяжёлое даже после сжатия (лимит 64 КБ).");
    }

    private static byte[] scaleSquarePng(BufferedImage src, int targetSize) throws Exception {
        int w = src.getWidth();
        int h = src.getHeight();
        double scale = Math.min((double) targetSize / w, (double) targetSize / h);
        int drawW = Math.max(1, (int) Math.round(w * scale));
        int drawH = Math.max(1, (int) Math.round(h * scale));
        int drawX = (targetSize - drawW) / 2;
        int drawY = (targetSize - drawH) / 2;

        BufferedImage out = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        if (w <= 64 && h <= 64) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        } else {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        }
        g.drawImage(src, drawX, drawY, drawW, drawH, null);
        g.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(out, "png", baos);
        return baos.toByteArray();
    }

    private static Path openOsFileDialog() throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            String psScript = "Add-Type -AssemblyName System.Windows.Forms; "
                    + "$dlg = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$dlg.Title = 'Выберите символ фракции'; "
                    + "$dlg.Filter = 'Изображения (*.png;*.jpg;*.jpeg)|*.png;*.jpg;*.jpeg|All files (*.*)|*.*'; "
                    + "if ($dlg.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output $dlg.FileName }";
            Process proc = new ProcessBuilder("powershell.exe", "-NoProfile", "-STA", "-Command", psScript)
                    .redirectErrorStream(true)
                    .start();
            String output = readSinglePathLine(proc);
            proc.waitFor();
            return output != null ? Path.of(output) : null;
        } else if (os.contains("mac")) {
            Process proc = new ProcessBuilder("osascript", "-e", "POSIX path of (choose file of type {\"public.png\", \"public.jpeg\"} with prompt \"Выберите символ фракции\")")
                    .redirectErrorStream(true)
                    .start();
            String output = readSinglePathLine(proc);
            int code = proc.waitFor();
            return (code == 0 && output != null) ? Path.of(output) : null;
        } else {
            Process proc = new ProcessBuilder("zenity", "--file-selection", "--title=Выберите символ фракции", "--file-filter=Images | *.png *.jpg *.jpeg")
                    .redirectErrorStream(true)
                    .start();
            String output = readSinglePathLine(proc);
            int code = proc.waitFor();
            return (code == 0 && output != null) ? Path.of(output) : null;
        }
    }

    private static String readSinglePathLine(Process proc) throws Exception {
        String result = null;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    result = trimmed;
                }
            }
        }
        return result;
    }
}
