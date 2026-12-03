package de.tum.bgu.msm.syntheticPopulationGenerator.Berlin2022.allocation;

import com.google.common.math.LongMath;
import de.tum.bgu.msm.container.DataContainer;
import de.tum.bgu.msm.data.job.Job;
import de.tum.bgu.msm.data.job.JobDataManager;
import de.tum.bgu.msm.data.person.Gender;
import de.tum.bgu.msm.data.person.Occupation;
import de.tum.bgu.msm.data.person.Person;
import de.tum.bgu.msm.syntheticPopulationGenerator.Berlin2022.CoefficientsReader;
import de.tum.bgu.msm.syntheticPopulationGenerator.Berlin2022.DataSetSynPop;
import de.tum.bgu.msm.syntheticPopulationGenerator.properties.PropertiesSynPop;
import de.tum.bgu.msm.utils.SiloUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class AssignPropertiesToJobs {

    private static final Logger logger = LogManager.getLogger(AssignPropertiesToJobs.class);

    private final DataSetSynPop dataSetSynPop;
    private final DataContainer dataContainer;
    private String[] jobStringTypes;
    JobDataManager jobData;
    Map<String, Map<String, Double>> coefficientsFullTime;
    Map<String, Map<String, Double>> coefficientsDuration;
    Map<String, Map<String, Double>> coefficientsStartTimeWorkday;
    Map<String, Map<String, Double>> coefficientsStartTimeWeekend;
    private int directJobDurationAssignments;
    private int legacyJobDurationAssignments;


    public AssignPropertiesToJobs(DataContainer dataContainer, DataSetSynPop dataSetSynPop){
        this.dataSetSynPop = dataSetSynPop;
        this.dataContainer = dataContainer;

    }


    public void run() {

        logger.info("   Running module: job properties assignment");

        readCoefficients();

        jobData = dataContainer.getJobDataManager();

        int assignedJobProperties = 0;
        int skippedNoJob = 0;
        directJobDurationAssignments = 0;
        legacyJobDurationAssignments = 0;

        for (Person pp : dataContainer.getHouseholdDataManager().getPersons()) {

            if (pp.getOccupation() != Occupation.EMPLOYED) {
                setNoJobProperties(pp);
                continue;
            }

            boolean hasValidJob = setFullOrPartTime(pp);

            if (!hasValidJob) {
                setNoJobProperties(pp);
                skippedNoJob++;
                continue;
            }

            setDurationAndStartTime(pp);

            assignedJobProperties++;

            if (LongMath.isPowerOfTwo(assignedJobProperties)) {
                logger.info("   Assigned job properties to " + assignedJobProperties + " persons.");
            }
        }

        logger.info("   Finished job properties assignment.");
        logger.info("   Assigned job properties to employed persons with valid jobs: " + assignedJobProperties);
        logger.info("   Skipped employed persons without valid assigned jobs: " + skippedNoJob);
        logger.info("   Full/part-time status read directly from Microcensus: " + directJobDurationAssignments);
        logger.info("   Full/part-time status assigned by legacy fallback: " + legacyJobDurationAssignments);
    }

    private boolean setFullOrPartTime(Person pp) {

        int jobId = pp.getJobId();

        if (jobId <= 0) {
            return false;
        }

        Job job = jobData.getJobFromId(jobId);

        if (job == null) {
            logger.warn("Person " + pp.getId() +
                    " has jobId " + jobId +
                    ", but no corresponding job object was found.");
            return false;
        }

        String jobDurationType = pp.getAttribute("jobDurationType")
                .map(Object::toString)
                .orElse("0");

        if ("fullTime".equals(jobDurationType) || "partTime".equals(jobDurationType)) {
            directJobDurationAssignments++;
            return true;
        }

        legacyJobDurationAssignments++;
        return setFullOrPartTimeUsingLegacyModel(pp, job);
    }

    // Retained from the 2011 implementation as a fallback for missing or invalid ed0100p values.
    private boolean setFullOrPartTimeUsingLegacyModel(Person pp, Job job) {

        String jobType = job.getType().trim();

        Map<String, Double> coefficientsByWorkerCategory = coefficientsFullTime.get(jobType);

        if (coefficientsByWorkerCategory == null) {
            logger.warn("No full-time coefficients found for job type " + jobType +
                    ". Person " + pp.getId() + " is assigned fullTime by default.");
            pp.setAttribute("jobDurationType", "fullTime");
            return true;
        }

        String workerCategory = getWorkerCategory(pp);

        Double probability = coefficientsByWorkerCategory.get(workerCategory);

        if (probability == null) {
            logger.warn("No full-time probability found for job type " + jobType +
                    " and worker category " + workerCategory +
                    ". Person " + pp.getId() + " is assigned fullTime by default.");
            pp.setAttribute("jobDurationType", "fullTime");
            return true;
        }

        if (probability > SiloUtil.getRandomNumberAsDouble()) {
            pp.setAttribute("jobDurationType", "fullTime");
        } else {
            pp.setAttribute("jobDurationType", "partTime");
        }

        return true;
    }

    private void setNoJobProperties(Person pp) {
        pp.setAttribute("jobDurationType", "0");
        pp.setAttribute("jobDuration", "0");
        pp.setAttribute("jobStartTimeWorkday", "0");
        pp.setAttribute("jobStartTimeWeekend", "0");
    }

    private void setDurationAndStartTime(Person pp) {

        String durationType = pp.getAttribute("jobDurationType")
                .map(Object::toString)
                .orElse("0");

        Map<String, Double> durationDistribution = coefficientsDuration.get(durationType);

        String durationInMinutes = durationDistribution == null
                ? ("partTime".equals(durationType) ? "240" : "480")
                : SiloUtil.select(durationDistribution);

        pp.setAttribute("jobDuration", durationInMinutes);

        String durationKey;

        if (Integer.parseInt(durationInMinutes) < 3 * 60) {
            durationKey = "0_3";
        } else if (Integer.parseInt(durationInMinutes) < 6 * 60) {
            durationKey = "4_6";
        } else if (Integer.parseInt(durationInMinutes) < 10 * 60) {
            durationKey = "7_10";
        } else {
            durationKey = "11+";
        }

        Map<String, Double> startTimeWorkdayDistribution =
                coefficientsStartTimeWorkday.get(durationKey);

        Map<String, Double> startTimeWeekendDistribution =
                coefficientsStartTimeWeekend.get(durationKey);

        String startTimeWorkdayInMinutes;
        String startTimeWeekendInMinutes;
        if (startTimeWorkdayDistribution == null || startTimeWeekendDistribution == null) {
            startTimeWorkdayInMinutes = "480";
            startTimeWeekendInMinutes = "0";
        } else {
            startTimeWorkdayInMinutes = SiloUtil.select(startTimeWorkdayDistribution);
            startTimeWeekendInMinutes = SiloUtil.select(startTimeWeekendDistribution);
        }

        pp.setAttribute("jobStartTimeWorkday", startTimeWorkdayInMinutes);
        pp.setAttribute("jobStartTimeWeekend", startTimeWeekendInMinutes);

        int jobId = pp.getJobId();

        if (jobId > 0) {
            Job job = jobData.getJobFromId(jobId);

            if (job != null) {
                int startTimeWorkdaySeconds = Integer.parseInt(startTimeWorkdayInMinutes) * 60;
                int durationSeconds = Integer.parseInt(durationInMinutes) * 60;

                job.setAttribute("startTimeInSeconds", startTimeWorkdaySeconds);
                job.setAttribute("workingTimeInSeconds", durationSeconds);
            }
        }
    }

    private void readCoefficients() {
        /*coefficients = PropertiesSynPop.get().main.fullTimeProbabilityTable;
        coefficients.buildStringIndex(1);*/
        coefficientsFullTime = new HashMap<>();
        coefficientsDuration = new HashMap<>();
        coefficientsStartTimeWeekend = new HashMap<>();
        coefficientsStartTimeWorkday = new HashMap<>();

        Path fullTimePath = Path.of(PropertiesSynPop.get().main.fullTimeFileName);
        Path durationPath = Path.of(PropertiesSynPop.get().main.durationFileName);
        Path startTimePath = Path.of(PropertiesSynPop.get().main.startTimeFileName);

        if (!Files.isRegularFile(fullTimePath)
                || !Files.isRegularFile(durationPath)
                || !Files.isRegularFile(startTimePath)) {
            logger.warn("Job-property coefficient files are incomplete. " +
                    "Using defaults: full-time, 480-minute duration, 08:00 weekday start, " +
                    "and no weekend start. Missing files: " +
                    missingCoefficientFiles(fullTimePath, durationPath, startTimePath));
            return;
        }

        for (String jobType : PropertiesSynPop.get().main.jobStringType) {
            Map<String, Double> coefficientsByJobType =
                    new CoefficientsReader(dataSetSynPop, jobType,
                            fullTimePath).readCoefficients();
            coefficientsFullTime.putIfAbsent(jobType, coefficientsByJobType);
        }
        coefficientsDuration.putIfAbsent("fullTime", new CoefficientsReader(dataSetSynPop, "duration_workFullTime",
                durationPath).readCoefficients());

        coefficientsDuration.put("partTime", new CoefficientsReader(dataSetSynPop, "duration_workHalfTime",
                durationPath).readCoefficients());

        String[] durationSegments = {"0_3","4_6","7_10","11+"};
        for (String duration : durationSegments){
            String durationWorkday = "work_wkday_duration_" + duration;
            coefficientsStartTimeWorkday.putIfAbsent(duration, new CoefficientsReader(dataSetSynPop, durationWorkday,
                    startTimePath).readCoefficients());

            String durationWeekend = "work_wkend_duration_" + duration;
            coefficientsStartTimeWeekend.putIfAbsent(duration, new CoefficientsReader(dataSetSynPop, durationWeekend,
                    startTimePath).readCoefficients());
        }
    }

    private String missingCoefficientFiles(Path... paths) {
        StringBuilder missing = new StringBuilder();
        for (Path path : paths) {
            if (!Files.isRegularFile(path)) {
                if (!missing.isEmpty()) {
                    missing.append(", ");
                }
                missing.append(path);
            }
        }
        return missing.toString();
    }

    private String getWorkerCategory(Person person) {

        String category = "";
            if (person.getAnnualIncome() < 500*12){
                category = "1";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            } else if (person.getAnnualIncome() < 900*12){
                category = "2";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            } else if (person.getAnnualIncome() < 1100*12){
                category = "3";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            } else if (person.getAnnualIncome() < 1300*12){
                category = "4";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            } else if (person.getAnnualIncome() < 1500*12){
                category = "5";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            } else {
                category = "6";
                if (person.getGender().equals(Gender.MALE)) {
                    category = category + "_M_1";
                } else {
                    category = category + "_F_";
                    if (person.getAge() < 31){
                        category = category + "2";
                    } else if (person.getAge() < 51){
                        category = category + "3";
                    } else {
                        category = category + "4";
                    }
                }
            }


        return category;
    }



}
