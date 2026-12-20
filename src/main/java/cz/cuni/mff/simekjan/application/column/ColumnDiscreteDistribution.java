package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnDiscreteFunctionDistribution;
import cz.cuni.mff.simekjan.model.FunctionDistribution;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class ColumnDiscreteDistribution {

    @Enumerated(EnumType.STRING)
    @Column(name = "discrete_function_distribution")
    private FunctionDistribution distribution;

    @Enumerated(EnumType.STRING)
    @Column(name = "discrete_function_start")
    private ColumnDiscreteFunctionDistribution.StartEnum start;

    @Column(name = "discrete_function_exponential_rate")
    private Double exponentialRate;

    @Column(name = "discrete_function_logarithmic_base")
    private Double logarithmicBase;

    @Column(name = "discrete_function_normal_mean")
    private Double normalMean;

    @Column(name = "discrete_function_normal_deviation")
    private Double normalDeviation;
}
