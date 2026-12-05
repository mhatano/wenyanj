package wenyanj.std;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.stream.Stream;

/**
 * 檔案入出操作（java.nio.file.Files 之漢字介面）。
 */
public final class 檔案 {
    private 檔案() {}

    public static String 讀文(String 徑) throws IOException {
        return Files.readString(Path.of(徑), StandardCharsets.UTF_8);
    }

    public static void 寫文(String 徑, String 容) throws IOException {
        Path p = Path.of(徑);
        if (p.getParent() != null) {
            Files.createDirectories(p.getParent());
        }
        Files.writeString(p, 容, StandardCharsets.UTF_8);
    }

    public static void 添文(String 徑, String 容) throws IOException {
        Path p = Path.of(徑);
        if (p.getParent() != null) {
            Files.createDirectories(p.getParent());
        }
        Files.writeString(p, 容, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    public static 列<String> 讀諸行(String 徑) throws IOException {
        return new 列<>(Files.readAllLines(Path.of(徑), StandardCharsets.UTF_8));
    }

    public static void 寫諸行(String 徑, 列<String> 諸行) throws IOException {
        Path p = Path.of(徑);
        if (p.getParent() != null) {
            Files.createDirectories(p.getParent());
        }
        Files.write(p, 諸行, StandardCharsets.UTF_8);
    }

    public static boolean 存否(String 徑) {
        return Files.exists(Path.of(徑));
    }

    public static boolean 乃目錄否(String 徑) {
        return Files.isDirectory(Path.of(徑));
    }

    public static boolean 刪(String 徑) throws IOException {
        return Files.deleteIfExists(Path.of(徑));
    }

    public static void 建目錄(String 徑) throws IOException {
        Files.createDirectories(Path.of(徑));
    }

    public static 列<String> 列目錄(String 徑) throws IOException {
        列<String> 果 = new 列<>();
        try (Stream<Path> s = Files.list(Path.of(徑))) {
            s.sorted().forEach(p -> 果.add(p.getFileName().toString()));
        }
        return 果;
    }

    public static long 大小(String 徑) throws IOException {
        return Files.size(Path.of(徑));
    }
}
