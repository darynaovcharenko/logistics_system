package ua.kpi.logistics.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReportData {
    public String unit;
    public String direction;
    @JsonProperty("report_date")
    public String reportDate;
    public List<ReportItem> items = new ArrayList<>();

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ReportItem {
        public String item;
        @JsonProperty("unit_of_measure")
        public String unitOfMeasure;
        public Double opening;
        public Double received;
        public Double consumed;
        public Double closing;
        public String evidence;
    }
}
