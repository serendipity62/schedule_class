package com.example;

import com.example.entity.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class GeneticAlgorithm {

    private final int populationSize;
    private final int generations;
    private final double crossoverRate;
    private final double mutationRate;
    private final int tournamentSize;

    private static final int LESSON_SEGMENTS = 10;
    private static final int DAYS_OF_WEEK = 5;

    public GeneticAlgorithm(int populationSize, int generations, double crossoverRate,
                            double mutationRate, int tournamentSize) {
        this.populationSize = populationSize;
        this.generations = generations;
        this.crossoverRate = crossoverRate;
        this.mutationRate = mutationRate;
        this.tournamentSize = tournamentSize;
    }

    // 主入口方法
    public List<Schedule> generateSchedule(SchedulingData data) {
        if (!initializeAndValidateData(data)) {
            return new ArrayList<>();
        }

        if (data.teachingTasks.isEmpty()) {
            System.out.println("WARN: 没有有效的排课任务，无法进行排课。");
            return new ArrayList<>();
        }

        Chromosome bestChromosome = runGA(data);

        if (bestChromosome == null || bestChromosome.getFitness() < 0) {
            System.out.println("\n排课失败：在指定代数内未能找到无冲突的解决方案。");
            return new ArrayList<>();
        }
        System.out.printf("\n排课成功！找到一个有效的课程表，最优适应度分数为: %.2f\n", bestChromosome.getFitness());
        System.out.println("正在将最优解转换为课程表...");

        // 调用转换方法时，将整个 data 对象传递进去
        List<Schedule> scheduleList = convertToScheduleList(bestChromosome, data);

        return scheduleList;
    }

    private boolean initializeAndValidateData(SchedulingData data) {
        System.out.println("开始校验数据完整性...");
        boolean isDataValid = true;

        Map<Integer, Course> courseMap = data.courses.stream().collect(Collectors.toMap(Course::getCourseId, c -> c));
        Map<Integer, Teacher> teacherMap = data.teachers.stream().collect(Collectors.toMap(Teacher::getTeacherId, t -> t));

        for (TeachingTask task : data.teachingTasks) {
            if (!courseMap.containsKey(task.getCourseId()) || !teacherMap.containsKey(task.getTeacherId())) {
                isDataValid = false;
            }
            List<ClassInfo> classList = data.taskClassesMap.get(task.getTaskId());
            if (classList == null || classList.isEmpty()) {
                isDataValid = false;
            }
            if (isDataValid && task.getTotalHours() % task.getHoursPerWeek() != 0) {
                isDataValid = false;
            }
        }

        if (!isDataValid) {
            System.err.println("数据校验失败！");
            return false;
        }

        FitnessCalculator.setTotalSchedulingUnits(data.teachingTasks.size());
        System.out.println("数据校验通过，共处理 " + data.teachingTasks.size() + " 个排课任务。");
        return true;
    }

    private Chromosome runGA(SchedulingData data) {
        List<Chromosome> population = initializePopulation(data);
        Chromosome bestChromosome = null;

        for (int gen = 0; gen < generations; gen++) {
            for (Chromosome individual : population) {
                individual.setFitness(FitnessCalculator.calculateFitness(individual));
            }
            population.sort(Comparator.comparingDouble(Chromosome::getFitness).reversed());
            Chromosome currentBest = population.get(0);

            if (bestChromosome == null || currentBest.getFitness() > bestChromosome.getFitness()) {
                bestChromosome = new Chromosome(currentBest.getGenes());
            }

            System.out.printf("--- [GA] Generation %d/%d --- Best score: %.2f\n", gen + 1, generations, bestChromosome.getFitness());

            if (bestChromosome.getFitness() >= FitnessCalculator.NO_HARD_CONFLICT_SCORE) {
                System.out.println("找到一个无硬性冲突的完美解！");
                return bestChromosome;
            }

            List<Chromosome> nextGeneration = new ArrayList<>();
            nextGeneration.add(bestChromosome);

            while (nextGeneration.size() < populationSize) {
                Chromosome parent1 = tournamentSelection(population);
                Chromosome parent2 = tournamentSelection(population);

                Chromosome child;
                if (ThreadLocalRandom.current().nextDouble() < crossoverRate) {
                    child = crossover(parent1, parent2);
                } else {
                    child = new Chromosome(parent1.getGenes());
                }

                mutate(child, data.classrooms);
                nextGeneration.add(child);
            }
            population = nextGeneration;
        }
        return bestChromosome;
    }

    private List<Chromosome> initializePopulation(SchedulingData data) {
        List<Chromosome> population = new ArrayList<>();
        Random rand = ThreadLocalRandom.current();

        Map<Integer, Course> courseMap = data.courses.stream().collect(Collectors.toMap(Course::getCourseId, c -> c));
        Map<Integer, Teacher> teacherMap = data.teachers.stream().collect(Collectors.toMap(Teacher::getTeacherId, t -> t));

        for (int i = 0; i < populationSize; i++) {
            List<Gene> genes = new ArrayList<>();
            for (TeachingTask task : data.teachingTasks) {
                Course course = courseMap.get(task.getCourseId());
                Teacher teacher = teacherMap.get(task.getTeacherId());

                List<ClassInfo> taskClasses = data.taskClassesMap.get(task.getTaskId());

                int totalWeeks = task.getTotalHours() / task.getHoursPerWeek();
                int startWeek = 1;
                int endWeek = totalWeeks;

                List<Classroom> suitableClassrooms = data.classrooms.stream()
                        .filter(r -> r.getRoomType().equals(course.getRequiredClassroomType()) &&
                                r.getCapacity() >= taskClasses.stream().mapToInt(ClassInfo::getStudentCount).sum())
                        .toList();

                Classroom randomClassroom = suitableClassrooms.isEmpty() ?
                        data.classrooms.get(rand.nextInt(data.classrooms.size())) :
                        suitableClassrooms.get(rand.nextInt(suitableClassrooms.size()));

                TimeSlot randomTimeSlot = new TimeSlot(
                        startWeek,
                        rand.nextInt(DAYS_OF_WEEK) + 1,
                        rand.nextInt(LESSON_SEGMENTS) + 1
                );

                genes.add(new Gene(course, taskClasses, teacher, randomClassroom, randomTimeSlot,
                        task.getTaskId(), startWeek, endWeek));
            }
            population.add(new Chromosome(genes));
        }
        return population;
    }

    private Chromosome tournamentSelection(List<Chromosome> population) {
        List<Chromosome> tournament = new ArrayList<>();
        Random rand = ThreadLocalRandom.current();
        for (int i = 0; i < tournamentSize; i++) {
            tournament.add(population.get(rand.nextInt(population.size())));
        }
        return Collections.max(tournament);
    }

    private Chromosome crossover(Chromosome parent1, Chromosome parent2) {
        Random rand = ThreadLocalRandom.current();
        List<Gene> parent1Genes = parent1.getGenes();
        List<Gene> parent2Genes = parent2.getGenes();
        List<Gene> childGenes = new ArrayList<>();

        for (int i = 0; i < parent1Genes.size(); i++) {
            Gene parentGene1 = parent1Genes.get(i);
            Gene parentGene2 = parent2Genes.get(i);
            Gene selectedGene = rand.nextDouble() < 0.5 ? parentGene1 : parentGene2;

            childGenes.add(new Gene(
                    selectedGene.getCourse(),
                    selectedGene.getClasses(),
                    selectedGene.getTeacher(),
                    selectedGene.getClassroom(),
                    selectedGene.getTimeSlot(),
                    selectedGene.getTaskId(),
                    selectedGene.getStartWeek(),
                    selectedGene.getEndWeek()
            ));
        }
        return new Chromosome(childGenes);
    }

    private void mutate(Chromosome chromosome, List<Classroom> classrooms) {
        Random rand = ThreadLocalRandom.current();
        if (chromosome.getFitness() < FitnessCalculator.NO_HARD_CONFLICT_SCORE) {
            List<Integer> conflictIndices = FitnessCalculator.getConflictGeneIndices(chromosome);
            if (!conflictIndices.isEmpty()) {
                int geneIndexToFix = conflictIndices.get(rand.nextInt(conflictIndices.size()));
                smartMutate(chromosome, geneIndexToFix, classrooms);
            }
        } else {
            for (int i = 0; i < chromosome.getGenes().size(); i++) {
                if (rand.nextDouble() < mutationRate) {
                    performRandomMutation(chromosome, i, classrooms);
                }
            }
        }
    }

    private void smartMutate(Chromosome chromosome, int geneIndex, List<Classroom> classrooms) {
        Gene oldGene = chromosome.getGenes().get(geneIndex);
        Random rand = ThreadLocalRandom.current();
        final int MAX_ATTEMPTS = 50;

        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            TimeSlot newTimeSlot = new TimeSlot(
                    oldGene.getStartWeek(),
                    rand.nextInt(DAYS_OF_WEEK) + 1,
                    rand.nextInt(LESSON_SEGMENTS) + 1
            );
            Classroom newClassroom = classrooms.get(rand.nextInt(classrooms.size()));

            if (FitnessCalculator.isConflict(oldGene, newTimeSlot, newClassroom, chromosome)) {
                continue;
            }

            Gene newGene = new Gene(oldGene.getCourse(), oldGene.getClasses(), oldGene.getTeacher(),
                    newClassroom, newTimeSlot, oldGene.getTaskId(), oldGene.getStartWeek(), oldGene.getEndWeek());
            chromosome.getGenes().set(geneIndex, newGene);
            return;
        }
        performRandomMutation(chromosome, geneIndex, classrooms);
    }

    private void performRandomMutation(Chromosome chromosome, int geneIndex, List<Classroom> classrooms) {
        Random rand = ThreadLocalRandom.current();
        Gene oldGene = chromosome.getGenes().get(geneIndex);

        TimeSlot newTimeSlot = new TimeSlot(
                oldGene.getStartWeek(),
                rand.nextInt(DAYS_OF_WEEK) + 1,
                rand.nextInt(LESSON_SEGMENTS) + 1);
        Classroom newClassroom = classrooms.get(rand.nextInt(classrooms.size()));

        chromosome.getGenes().set(geneIndex, new Gene(
                oldGene.getCourse(), oldGene.getClasses(), oldGene.getTeacher(),
                rand.nextBoolean() ? newClassroom : oldGene.getClassroom(),
                rand.nextBoolean() ? newTimeSlot : oldGene.getTimeSlot(),
                oldGene.getTaskId(), oldGene.getStartWeek(), oldGene.getEndWeek()));
    }

    private List<Schedule> convertToScheduleList(Chromosome bestChromosome, SchedulingData data) {
        List<Schedule> scheduleList = new ArrayList<>();
        for (Gene gene : bestChromosome.getGenes()) {
            List<ClassInfo> classes = gene.getClasses(); // 先获取原班级列表

            // 如果原班级列表为空，从 data 中重新获取
            if (classes == null || classes.isEmpty()) {
                classes = data.taskClassesMap.get(gene.getTaskId());
                if (classes == null || classes.isEmpty()) {
                    System.out.println("警告：转换时发现基因的班级列表为空，任务ID: " + gene.getTaskId() + "。跳过。");
                    continue;
                }
                // 基于原基因的字段和新的 classes 创建新 Gene 对象（因为 classes 是 final，无法直接修改）
                gene = new Gene(
                        gene.getCourse(),
                        classes,
                        gene.getTeacher(),
                        gene.getClassroom(),
                        gene.getTimeSlot(),
                        gene.getTaskId(),
                        gene.getStartWeek(),
                        gene.getEndWeek()
                );
            }

            // 正常转换逻辑（使用更新后的 gene 对象）
            Schedule schedule = new Schedule();
            schedule.setCourseId(gene.getCourse().getCourseId());
            schedule.setTeacherId(gene.getTeacher().getTeacherId());
            schedule.setClassroomId(gene.getClassroom().getClassroomId());
            schedule.setDayOfWeek(gene.getTimeSlot().getDayOfWeek());
            schedule.setLessonTime(gene.getTimeSlot().getTimeSegment()); // 注意：原代码写的是 getLesson()，可能是笔误，应为 getTimeSegment()
            schedule.setStartWeek(gene.getStartWeek());
            schedule.setEndWeek(gene.getEndWeek());
            schedule.setSemesterId(data.semesterId);

            // 设置班级关联
            for (ClassInfo classInfo : gene.getClasses()) {
                ScheduleClass sc = new ScheduleClass();
                sc.setClassId(classInfo.getClassId());
                schedule.addScheduleClass(sc);
            }

            scheduleList.add(schedule);
        }
        System.out.println("convertToScheduleList转换完成：共生成" + scheduleList.size() + "条记录");
        return scheduleList;
    }
}