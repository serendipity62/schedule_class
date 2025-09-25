package com.example;

import com.example.entity.ClassInfo;
import com.example.entity.Gene;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class FitnessCalculator {

    // --- 约束权重 ---
    public static final double NO_HARD_CONFLICT_SCORE = 10000.0;
    private static final double HARD_CONSTRAINT_PENALTY = 1000.0;
    private static final double MORNING_BIAS_REWARD = 5.0;

    // 新增：连堂奖励
    private static final double CONSECUTIVE_CLASS_REWARD = 50.0;

    private static int totalSchedulingUnits;

    public static void setTotalSchedulingUnits(int count) {
        totalSchedulingUnits = count;
    }

    public static double calculateFitness(Chromosome chromosome) {
        if (chromosome == null || chromosome.getGenes() == null || chromosome.getGenes().isEmpty()) {
            return -Double.MAX_VALUE;
        }

        if (chromosome.getGenes().size() != totalSchedulingUnits) {
            return -Double.MAX_VALUE;
        }

        int hardConflictCount = getHardConflictCount(chromosome);
        if (hardConflictCount > 0) {
            return -(hardConflictCount * HARD_CONSTRAINT_PENALTY);
        }

        double softFitness = 0.0;
        softFitness += checkMorningBias(chromosome) * MORNING_BIAS_REWARD;

        // 新增：计算连堂奖励
        softFitness += checkConsecutiveClasses(chromosome) * CONSECUTIVE_CLASS_REWARD;

        return NO_HARD_CONFLICT_SCORE + softFitness;
    }

    public static int getHardConflictCount(Chromosome chromosome) {
        int conflictCount = 0;
        List<Gene> genes = chromosome.getGenes();

        for (int i = 0; i < genes.size(); i++) {
            Gene gene1 = genes.get(i);

            int totalStudents = gene1.getClasses().stream().mapToInt(ClassInfo::getStudentCount).sum();
            if (gene1.getClassroom().getCapacity() < totalStudents) {
                conflictCount++;
            }
            if (!gene1.getCourse().getRequiredClassroomType().equals(gene1.getClassroom().getRoomType())) {
                conflictCount++;
            }

            for (int j = i + 1; j < genes.size(); j++) {
                Gene gene2 = genes.get(j);

                boolean weekOverlap = (gene1.getStartWeek() <= gene2.getEndWeek()) && (gene2.getStartWeek() <= gene1.getEndWeek());
                if (!weekOverlap) {
                    continue;
                }

                boolean timeOverlap = gene1.getTimeSlot().getDayOfWeek() == gene2.getTimeSlot().getDayOfWeek() &&
                        gene1.getTimeSlot().getTimeSegment() == gene2.getTimeSlot().getTimeSegment();

                if (timeOverlap) {
                    if (gene1.getTeacher().getTeacherId().equals(gene2.getTeacher().getTeacherId())) {
                        conflictCount++;
                    }
                    if (gene1.getClassroom().getClassroomId().equals(gene2.getClassroom().getClassroomId())) {
                        conflictCount++;
                    }
                    Set<Integer> classIds1 = gene1.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                    Set<Integer> classIds2 = gene2.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                    classIds1.retainAll(classIds2);
                    if (!classIds1.isEmpty()) {
                        conflictCount++;
                    }
                }
            }
        }
        return conflictCount;
    }

    // 修复点: 添加公共静态方法 isConflict
    public static boolean isConflict(Gene newGene, TimeSlot newTimeSlot, com.example.entity.Classroom newClassroom, Chromosome chromosome) {
        // 检查新教室容量和类型
        int studentCount = newGene.getClasses().stream().mapToInt(ClassInfo::getStudentCount).sum();
        if (newClassroom.getCapacity() < studentCount || !newClassroom.getRoomType().equals(newGene.getCourse().getRequiredClassroomType())) {
            return true;
        }

        // 遍历染色体中的所有基因，检查是否有冲突
        for (Gene existingGene : chromosome.getGenes()) {
            if (newGene.equals(existingGene)) {
                continue; // 跳过与自己的比较
            }

            boolean weekOverlap = (newGene.getStartWeek() <= existingGene.getEndWeek()) && (existingGene.getStartWeek() <= newGene.getEndWeek());
            if (!weekOverlap) {
                continue;
            }

            boolean timeOverlap = newTimeSlot.getDayOfWeek() == existingGene.getTimeSlot().getDayOfWeek() &&
                    newTimeSlot.getTimeSegment() == existingGene.getTimeSlot().getTimeSegment();
            if (timeOverlap) {
                // 检查教师、教室、班级冲突
                if (newGene.getTeacher().getTeacherId().equals(existingGene.getTeacher().getTeacherId())) {
                    return true;
                }
                if (newClassroom.getClassroomId().equals(existingGene.getClassroom().getClassroomId())) {
                    return true;
                }
                Set<Integer> newClassIds = newGene.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                Set<Integer> existingClassIds = existingGene.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                newClassIds.retainAll(existingClassIds);
                if (!newClassIds.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static List<Integer> getConflictGeneIndices(Chromosome chromosome) {
        Set<Integer> conflictIndices = new HashSet<>();
        List<Gene> genes = chromosome.getGenes();

        for (int i = 0; i < genes.size(); i++) {
            Gene gene1 = genes.get(i);

            int totalStudents = gene1.getClasses().stream().mapToInt(ClassInfo::getStudentCount).sum();
            if (gene1.getClassroom().getCapacity() < totalStudents ||
                    !gene1.getCourse().getRequiredClassroomType().equals(gene1.getClassroom().getRoomType())) {
                conflictIndices.add(i);
            }

            for (int j = i + 1; j < genes.size(); j++) {
                Gene gene2 = genes.get(j);

                boolean weekOverlap = (gene1.getStartWeek() <= gene2.getEndWeek()) && (gene2.getStartWeek() <= gene1.getEndWeek());
                if (!weekOverlap) {
                    continue;
                }

                boolean timeOverlap = gene1.getTimeSlot().getDayOfWeek() == gene2.getTimeSlot().getDayOfWeek() &&
                        gene1.getTimeSlot().getTimeSegment() == gene2.getTimeSlot().getTimeSegment();

                if (timeOverlap) {
                    if (gene1.getTeacher().getTeacherId().equals(gene2.getTeacher().getTeacherId()) ||
                            gene1.getClassroom().getClassroomId().equals(gene2.getClassroom().getClassroomId())) {
                        conflictIndices.add(i);
                        conflictIndices.add(j);
                    }
                    Set<Integer> classIds1 = gene1.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                    Set<Integer> classIds2 = gene2.getClasses().stream().map(ClassInfo::getClassId).collect(Collectors.toSet());
                    classIds1.retainAll(classIds2);
                    if (!classIds1.isEmpty()) {
                        conflictIndices.add(i);
                        conflictIndices.add(j);
                    }
                }
            }
        }
        return new ArrayList<>(conflictIndices);
    }

    // 修复连堂检查逻辑，使用 == 运算符
    private static double checkConsecutiveClasses(Chromosome chromosome) {
        double reward = 0;
        Set<String> processedPairs = new HashSet<>();
        List<Gene> genes = chromosome.getGenes();

        for (int i = 0; i < genes.size(); i++) {
            Gene gene1 = genes.get(i);

            // 如果这个基因的课程已经和其他基因形成连堂并被处理，则跳过
            String key1 = gene1.getTaskId() + "-" + gene1.getTimeSlot().getDayOfWeek() + "-" + gene1.getTimeSlot().getTimeSegment();
            if(processedPairs.contains(key1)) {
                continue;
            }

            for (int j = i + 1; j < genes.size(); j++) {
                Gene gene2 = genes.get(j);

                // 检查是否是同一教学任务，并且时间段连续且在同一天
                // 将 .equals() 替换为 ==
                if (gene1.getTaskId() == gene2.getTaskId() &&
                        gene1.getTimeSlot().getDayOfWeek() == gene2.getTimeSlot().getDayOfWeek() &&
                        Math.abs(gene1.getTimeSlot().getTimeSegment() - gene2.getTimeSlot().getTimeSegment()) == 1) {

                    reward += 1;

                    // 标记这对基因已经处理，避免重复计算
                    String key2 = gene2.getTaskId() + "-" + gene2.getTimeSlot().getDayOfWeek() + "-" + gene2.getTimeSlot().getTimeSegment();
                    processedPairs.add(key1);
                    processedPairs.add(key2);
                    break; // 找到连堂后，跳出内层循环，避免一个基因与多个基因连堂
                }
            }
        }
        return reward;
    }

    private static double checkMorningBias(Chromosome chromosome) {
        double reward = 0;
        for (Gene gene : chromosome.getGenes()) {
            int segment = gene.getTimeSlot().getTimeSegment();
            if (segment >= 1 && segment <= 4) {
                reward += 1;
                if ("必修".equals(gene.getCourse().getCourseType())) {
                    reward += 2;
                }
            }
            if(segment >= 9) {
                reward -= 10;
            }
        }
        return reward;
    }

    public static void printConflictDetails(Chromosome chromosome, int limit) {
        System.out.println("检测到硬性冲突，部分冲突详情如下：");
        List<Integer> conflictIndices = getConflictGeneIndices(chromosome);
        Set<Integer> printedIndices = new HashSet<>();

        for (int i = 0; i < Math.min(conflictIndices.size(), limit * 2) && printedIndices.size() < limit; i++) {
            int index = conflictIndices.get(i);
            if(printedIndices.contains(index)) continue;

            Gene conflictGene = chromosome.getGenes().get(index);
            System.out.printf("- 教学任务ID: %d, 课程: %s, 教师: %s, 教室: %s, 时间: 周%d-%d, 周%d-第%d节\n",
                    conflictGene.getTaskId(),
                    conflictGene.getCourse().getCourseName(),
                    conflictGene.getTeacher().getName(),
                    conflictGene.getClassroom().getRoomName(),
                    conflictGene.getStartWeek(),
                    conflictGene.getEndWeek(),
                    conflictGene.getTimeSlot().getDayOfWeek(),
                    conflictGene.getTimeSlot().getTimeSegment());
            printedIndices.add(index);
        }
    }
}