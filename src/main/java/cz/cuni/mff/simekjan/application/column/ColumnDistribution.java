package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnFunctionDistribution;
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
public class ColumnDistribution {

    @Enumerated(EnumType.STRING)
    @Column(name = "function_distribution")
    private FunctionDistribution distribution;

    @Column(name = "function_min")
    private String min;

    @Column(name = "function_max")
    private String max;

    @Enumerated(EnumType.STRING)
    @Column(name = "function_start")
    private ColumnFunctionDistribution.StartEnum start;

    @Column(name = "function_exponential_rate")
    private Double exponentialRate;

    @Column(name = "function_logarithmic_base")
    private Double logarithmicBase;

    @Column(name = "function_normal_mean")
    private Double normalMean;

    @Column(name = "function_normal_deviation")
    private Double normalDeviation;
}
