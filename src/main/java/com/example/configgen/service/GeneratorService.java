package com.example.configgen.service;

import com.example.configgen.entity.Project;
import com.example.configgen.mapper.ProjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeneratorService {

    private final ProjectMapper projectMapper;
    private final TemplateEngine templateEngine;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${generator.output-dir:./output}")
    private String outputDir;

    public Project createProject(String name, Map<String, Object> params) throws Exception {
        Project project = new Project();
        project.setId(UUID.randomUUID().toString().substring(0, 8));
        project.setName(name);
        project.setParams(objectMapper.writeValueAsString(params));
        project.setVersion(1);
        project.setCreatedAt(LocalDateTime.now());
        project.setUpdatedAt(LocalDateTime.now());
        projectMapper.insert(project);
        return project;
    }

    public List<Project> listProjects() {
        return projectMapper.selectList(new LambdaQueryWrapper<Project>().orderByDesc(Project::getCreatedAt));
    }

    public Project getProject(String id) {
        return projectMapper.selectById(id);
    }

    @SuppressWarnings("unchecked")
    public List<GeneratedFile> preview(String id) throws Exception {
        Project project = projectMapper.selectById(id);
        if (project == null) throw new RuntimeException("project not found");
        Map<String, Object> params = objectMapper.readValue(project.getParams(), Map.class);
        return generateFiles(params);
    }

    @SuppressWarnings("unchecked")
    public List<GeneratedFile> generate(String id) throws Exception {
        Project project = projectMapper.selectById(id);
        if (project == null) throw new RuntimeException("project not found");
        Map<String, Object> params = objectMapper.readValue(project.getParams(), Map.class);

        List<GeneratedFile> files = generateFiles(params);

        // 写入磁盘
        Path projectDir = Paths.get(outputDir, id);
        if (Files.exists(projectDir)) {
            Files.walk(projectDir).sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
        }
        Files.createDirectories(projectDir);

        for (GeneratedFile f : files) {
            Path filePath = projectDir.resolve(f.getName());
            Files.createDirectories(filePath.getParent());
            Files.writeString(filePath, f.getContent());
        }
        log.info("[Generator] generated {} files for project {}", files.size(), id);
        return files;
    }

    public String getZipPath(String id) throws IOException {
        Path projectDir = Paths.get(outputDir, id);
        if (!Files.exists(projectDir)) throw new RuntimeException("please generate first");

        Path zipPath = Paths.get(outputDir, id + ".zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipPath.toFile()))) {
            Files.walk(projectDir).filter(Files::isRegularFile).forEach(path -> {
                try {
                    String entryName = projectDir.relativize(path).toString().replace("\\", "/");
                    zos.putNextEntry(new ZipEntry(entryName));
                    Files.copy(path, zos);
                    zos.closeEntry();
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        return zipPath.toString();
    }

    private List<GeneratedFile> generateFiles(Map<String, Object> params) {
        List<GeneratedFile> files = new ArrayList<>();
        Context ctx = new Context();
        params.forEach(ctx::setVariable);

        files.add(new GeneratedFile("Dockerfile", templateEngine.process("Dockerfile", ctx)));
        files.add(new GeneratedFile("docker-compose.yaml", templateEngine.process("docker-compose", ctx)));
        files.add(new GeneratedFile("configs/config.yaml", templateEngine.process("config", ctx)));
        files.add(new GeneratedFile("Makefile", templateEngine.process("Makefile", ctx)));

        if (Boolean.TRUE.equals(params.get("enableHttps"))) {
            files.add(new GeneratedFile("nginx.conf", templateEngine.process("nginx", ctx)));
        }
        return files;
    }

    @Data
    @lombok.AllArgsConstructor
    public static class GeneratedFile {
        private String name;
        private String content;
    }
}
