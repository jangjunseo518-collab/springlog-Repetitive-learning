package com.springlog.repetitivelearning.health;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class UploadDirectoryHealthIndicator implements HealthIndicator {

  private final Path uploadPath;

  public UploadDirectoryHealthIndicator(
      @Value("${sprintlog.file-directory}") String uploadPathByYaml) {
    this.uploadPath = Paths.get(uploadPathByYaml).toAbsolutePath().normalize();
  }

  @Override
  public Health health() {
    if (!Files.isDirectory(uploadPath)) {
      return Health.down()
          .withDetail("reason", "업로드 디렉터리가 없습니다.")
          .build();
    }
    if (!Files.isWritable(uploadPath)) {
      return Health.down()
          .withDetail("reason", "업로드 디렉터리에 쓰기 권한이 없습니다.")
          .build();
    }
    return Health.up().build();
  }
}
