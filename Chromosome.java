package com.example;

import com.example.entity.ClassInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 染色体类，代表一个完整的排课解决方案（一张完整的课程表）。
 * 它由一组基因构成，并包含一个适应度分数。
 */
public class Chromosome implements Comparable<Chromosome> {

    private final List<com.example.entity.Gene> genes;
    private double fitness = 0.0;

    // 性能优化：缓存占用图，避免在适应度计算中重复计算
    private transient Map<String, List<com.example.entity.Gene>> occupancyMap;

    public Chromosome(List<com.example.entity.Gene> genes) {
        // 创建基因列表的防御性拷贝，防止外部修改
        this.genes = new ArrayList<>(genes);
    }

    /**
     * 获取占用图，用于快速检测冲突。
     * key的格式示例: "W1-D1-S1-t-101" (教师), "W1-D1-S1-r-202" (教室), "W1-D1-S1-c-303" (班级)
     * 使用懒加载模式，仅在首次调用时计算。
     * @return 占用图
     */
    public Map<String, List<com.example.entity.Gene>> getOccupancyMap() {
        if (this.occupancyMap == null) {
            this.occupancyMap = new HashMap<>();
            for (com.example.entity.Gene gene : genes) {
                if (gene == null || gene.getTimeSlot() == null) continue;
                String timeKey = gene.getTimeSlot().toString();

                // 教师占用
                if (gene.getTeacher() != null) {
                    String teacherKey = timeKey + "-t-" + gene.getTeacher().getTeacherId();
                    occupancyMap.computeIfAbsent(teacherKey, k -> new ArrayList<>()).add(gene);
                }

                // 教室占用
                if (gene.getClassroom() != null) {
                    String classroomKey = timeKey + "-r-" + gene.getClassroom().getClassroomId();
                    occupancyMap.computeIfAbsent(classroomKey, k -> new ArrayList<>()).add(gene);
                }

                // 班级占用
                if (gene.getClasses() != null) {
                    for (ClassInfo aClass : gene.getClasses()) {
                        String classKey = timeKey + "-c-" + aClass.getClassId();
                        occupancyMap.computeIfAbsent(classKey, k -> new ArrayList<>()).add(gene);
                    }
                }
            }
        }
        return this.occupancyMap;
    }

    // --- Standard Getters and Setters ---

    public List<com.example.entity.Gene> getGenes() {
        return genes;
    }

    public double getFitness() {
        return fitness;
    }

    public void setFitness(double fitness) {
        this.fitness = fitness;
        // 当适应度更新时，占用图可能已经过时（如果基因被修改），清空它以便下次重新计算
        this.occupancyMap = null;
    }

    /**
     * 实现Comparable接口，用于根据适应度对染色体进行排序（从高到低）。
     */
    @Override
    public int compareTo(Chromosome other) {
        return Double.compare(other.fitness, this.fitness);
    }
}