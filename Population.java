package com.example;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;

@Data
@Setter
@Getter
public class Population {
    private List<Chromosome> chromosomes;

    public Population(int size) {
        this.chromosomes = new ArrayList<>(size);
    }

    public List<Chromosome> getChromosomes() {
        return chromosomes;
    }

    public void setChromosomes(List<Chromosome> chromosomes) {
        this.chromosomes = chromosomes;
    }

    public void addChromosome(Chromosome chromosome) {
        this.chromosomes.add(chromosome);
    }

    public Chromosome getFittest() {
        return chromosomes.stream()
                .max(Comparator.comparingDouble(Chromosome::getFitness))
                .orElse(null);
    }
}
