package de.tum.bgu.msm;

import de.tum.bgu.msm.container.ModelContainer;
import de.tum.bgu.msm.data.dwelling.DwellingFactory;
import de.tum.bgu.msm.data.household.Household;
import de.tum.bgu.msm.data.household.HouseholdFactory;
import de.tum.bgu.msm.data.mito.MitoDataConverterBerlinBrandenburg;
import de.tum.bgu.msm.data.person.PersonFactory;
import de.tum.bgu.msm.events.impls.household.MoveEvent;
import de.tum.bgu.msm.matsim.MatsimData;
import de.tum.bgu.msm.matsim.MatsimScenarioAssembler;
import de.tum.bgu.msm.matsim.MatsimTransportModel;
import de.tum.bgu.msm.matsim.SimpleCommuteModeChoiceMatsimScenarioAssembler;
import de.tum.bgu.msm.mito.MitoMatsimScenarioAssembler;
import de.tum.bgu.msm.models.EducationModelBerlinBrandenburg;
import de.tum.bgu.msm.models.MarriageModelBerlinBrandenburg;
import de.tum.bgu.msm.models.autoOwnership.CreateCarOwnershipModel;
import de.tum.bgu.msm.models.carOwnership.CreateCarOwnershipModelBerlinBrandenburg;
import de.tum.bgu.msm.models.carOwnership.UpdateCarOwnershipModelBerlinBrandenburg;
import de.tum.bgu.msm.models.construction.ConstructionDemandStrategyBerlinBrandenburg;
import de.tum.bgu.msm.models.demography.birth.BirthModelImpl;
import de.tum.bgu.msm.models.demography.birth.DefaultBirthStrategy;
import de.tum.bgu.msm.models.demography.birthday.BirthdayModel;
import de.tum.bgu.msm.models.demography.birthday.BirthdayModelImpl;
import de.tum.bgu.msm.models.demography.death.DeathModel;
import de.tum.bgu.msm.models.demography.death.DeathModelImpl;
import de.tum.bgu.msm.models.demography.death.DefaultDeathStrategy;
import de.tum.bgu.msm.models.demography.divorce.DefaultDivorceStrategy;
import de.tum.bgu.msm.models.demography.divorce.DivorceModel;
import de.tum.bgu.msm.models.demography.divorce.DivorceModelImpl;
import de.tum.bgu.msm.models.demography.driversLicense.DefaultDriversLicenseStrategy;
import de.tum.bgu.msm.models.demography.driversLicense.DriversLicenseModel;
import de.tum.bgu.msm.models.demography.driversLicense.DriversLicenseModelImpl;
import de.tum.bgu.msm.models.demography.education.EducationModel;
import de.tum.bgu.msm.models.demography.employment.EmploymentModel;
import de.tum.bgu.msm.models.demography.employment.EmploymentModelImpl;
import de.tum.bgu.msm.models.demography.leaveParentalHousehold.DefaultLeaveParentalHouseholdStrategy;
import de.tum.bgu.msm.models.demography.leaveParentalHousehold.LeaveParentHhModel;
import de.tum.bgu.msm.models.demography.leaveParentalHousehold.LeaveParentHhModelImpl;
import de.tum.bgu.msm.models.demography.marriage.DefaultMarriageStrategy;
import de.tum.bgu.msm.models.demography.marriage.MarriageModel;
import de.tum.bgu.msm.models.jobmography.JobMarketUpdate;
import de.tum.bgu.msm.models.jobmography.JobMarketUpdateImpl;
import de.tum.bgu.msm.models.modeChoice.SimpleCommuteModeChoice;
import de.tum.bgu.msm.models.realEstate.construction.*;
import de.tum.bgu.msm.models.realEstate.demolition.DefaultDemolitionStrategy;
import de.tum.bgu.msm.models.realEstate.demolition.DemolitionModel;
import de.tum.bgu.msm.models.realEstate.demolition.DemolitionModelImpl;
import de.tum.bgu.msm.models.realEstate.pricing.DefaultPricingStrategy;
import de.tum.bgu.msm.models.realEstate.pricing.PricingModel;
import de.tum.bgu.msm.models.realEstate.pricing.PricingModelImpl;
import de.tum.bgu.msm.models.realEstate.renovation.DefaultRenovationStrategy;
import de.tum.bgu.msm.models.realEstate.renovation.RenovationModel;
import de.tum.bgu.msm.models.realEstate.renovation.RenovationModelImpl;
import de.tum.bgu.msm.models.relocation.moves.*;
import de.tum.bgu.msm.models.relocation.HousingStrategyBerlinBrandenburg;
import de.tum.bgu.msm.models.relocation.InOutMigrationBerlinBrandenburg;
import de.tum.bgu.msm.models.relocation.migration.InOutMigration;
import de.tum.bgu.msm.models.transportModel.TransportModel;
import de.tum.bgu.msm.properties.Properties;
import de.tum.bgu.msm.schools.DataContainerWithSchools;
import de.tum.bgu.msm.utils.SiloUtil;
import org.matsim.api.core.v01.Scenario;
import org.matsim.core.config.Config;
import org.matsim.core.scenario.ScenarioUtils;

import java.util.Collection;
import java.util.Collections;

import static de.tum.bgu.msm.matsim.ZoneConnectorManagerImpl.*;

public class ModelBuilderBerlinBrandenburg {

    public static ModelContainer getModelContainer(DataContainerWithSchools dataContainer, Properties properties, Config config) {

        PersonFactory ppFactory = dataContainer.getHouseholdDataManager().getPersonFactory();
        HouseholdFactory hhFactory = dataContainer.getHouseholdDataManager().getHouseholdFactory();
        DwellingFactory ddFactory = dataContainer.getRealEstateDataManager().getDwellingFactory();

        final BirthModelImpl birthModel = new BirthModelImpl(dataContainer, ppFactory, properties, new DefaultBirthStrategy(), SiloUtil.provideNewRandom());

        BirthdayModel birthdayModel = new BirthdayModelImpl(dataContainer, properties, SiloUtil.provideNewRandom());

        DeathModel deathModel = new DeathModelImpl(dataContainer, properties, new DefaultDeathStrategy(), SiloUtil.provideNewRandom());

//        MovesModelImpl movesModel = new MovesModelImpl(
//                dataContainer, properties,
//                new DefaultMovesStrategy(),
//                new HousingStrategyBerlinBrandenburg(dataContainer,
//                        properties,
//                        dataContainer.getTravelTimes(),
//                        new DefaultDwellingProbabilityStrategy(),
//                        new DwellingUtilityStrategyImpl(),
//                        new RegionUtilityStrategyImpl(),
//                        new RegionProbabilityStrategyImpl(),
//                        new SimpleCommuteModeChoice(dataContainer, properties, SiloUtil.provideNewRandom())
//                ), SiloUtil.provideNewRandom());


        final MovesModel movesModel = new MovesModel(){
            @Override public int searchForNewDwelling( Household household ){
                return -1; // means no dwelling was found
            }
            @Override public void moveHousehold( Household hh, int idOldDD, int idNewDD ){
                // do nothing
            }
            @Override public Collection<MoveEvent> getEventsForCurrentYear(int year ){
                return Collections.emptyList();
            }
            @Override public boolean handleEvent( MoveEvent event ){
                // this should not happen.  Maybe test?
                // If this is needed, one cold use MovesModelImpl as a delegate and then go from there.
                return false;
            }
            @Override public void setup(){
                // do nothing
            }
            @Override public void prepareYear( int year ){
                // do nothing
            }
            @Override public void endYear( int year ){
                // do nothing
            }
            @Override public void endSimulation(){
                // do nothing
            }
        };




        CreateCarOwnershipModel carOwnershipModel = new CreateCarOwnershipModelBerlinBrandenburg(dataContainer);

        DivorceModel divorceModel = new DivorceModelImpl(
                dataContainer, movesModel, carOwnershipModel, hhFactory,
                properties, new DefaultDivorceStrategy(), SiloUtil.provideNewRandom());

        DriversLicenseModel driversLicenseModel = new DriversLicenseModelImpl(dataContainer, properties, new DefaultDriversLicenseStrategy(), SiloUtil.provideNewRandom());

        EducationModel educationModel = new EducationModelBerlinBrandenburg(dataContainer, properties, SiloUtil.provideNewRandom());

        EmploymentModel employmentModel = new EmploymentModelImpl(dataContainer, properties, SiloUtil.provideNewRandom());

        LeaveParentHhModel leaveParentsModel = new LeaveParentHhModelImpl(dataContainer, movesModel,
                carOwnershipModel, hhFactory, properties, new DefaultLeaveParentalHouseholdStrategy(), SiloUtil.provideNewRandom());

        JobMarketUpdate jobMarketUpdateModel = new JobMarketUpdateImpl(dataContainer, properties, SiloUtil.provideNewRandom());

        ConstructionModel construction = new ConstructionModelImpl(dataContainer, ddFactory,
                properties, new DefaultConstructionLocationStrategy(), new ConstructionDemandStrategyBerlinBrandenburg(), SiloUtil.provideNewRandom());


        PricingModel pricing = new PricingModelImpl(dataContainer, properties, new DefaultPricingStrategy(), SiloUtil.provideNewRandom());

        RenovationModel renovation = new RenovationModelImpl(dataContainer, properties, new DefaultRenovationStrategy(), SiloUtil.provideNewRandom());

        ConstructionOverwrite constructionOverwrite = new ConstructionOverwriteImpl(dataContainer, ddFactory, properties, SiloUtil.provideNewRandom());

        InOutMigration inOutMigration = new InOutMigrationBerlinBrandenburg(dataContainer, employmentModel, movesModel,
                carOwnershipModel, driversLicenseModel, properties);

        DemolitionModel demolition = new DemolitionModelImpl(dataContainer, movesModel,
                inOutMigration, properties, new DefaultDemolitionStrategy(), SiloUtil.provideNewRandom());

        MarriageModel marriageModel = new MarriageModelBerlinBrandenburg(dataContainer, movesModel, inOutMigration,
                carOwnershipModel, hhFactory, properties, new DefaultMarriageStrategy(), SiloUtil.provideNewRandom());


        TransportModel transportModel;
        MatsimScenarioAssembler scenarioAssembler;


        MatsimData matsimData = null;
        if (config != null) {
            final Scenario scenario = ScenarioUtils.loadScenario(config);
            matsimData = new MatsimData(config, properties, ZoneConnectorMethod.WEIGHTED_BY_POPULATION, dataContainer, scenario.getNetwork(), scenario.getTransitSchedule());
        }
        switch (properties.transportModel.transportModelIdentifier) {
            case MITO_MATSIM:
                scenarioAssembler = new MitoMatsimScenarioAssembler(dataContainer, properties, new MitoDataConverterBerlinBrandenburg());
                transportModel = new MatsimTransportModel(dataContainer, config, properties, scenarioAssembler, matsimData);
                break;
            case MATSIM:
                SimpleCommuteModeChoice commuteModeChoice = new SimpleCommuteModeChoice(dataContainer, properties, SiloUtil.provideNewRandom());
                scenarioAssembler = new SimpleCommuteModeChoiceMatsimScenarioAssembler(dataContainer, properties, commuteModeChoice);
                transportModel = new MatsimTransportModel(dataContainer, config, properties, scenarioAssembler, matsimData);
                break;
            case NONE:
            default:
                transportModel = null;
        }

//        final ModelContainer modelContainer = new ModelContainer(
//                birthModel, birthdayModel,
//                deathModel, marriageModel,
//                divorceModel, driversLicenseModel,
//                educationModel, employmentModel,
//                leaveParentsModel, jobMarketUpdateModel,
//                construction, demolition, pricing, renovation,
//                constructionOverwrite, inOutMigration, movesModel, transportModel);

//        final ModelContainer modelContainer = new ModelContainer(
//                birthModel, birthdayModel,
//                deathModel, marriageModel,
//                divorceModel, null,
//                null, null,
//                null, null,
//                null, null, null, null,
//                null, null, movesModel, transportModel);


        final ModelContainer modelContainer = new ModelContainer(
                birthModel, birthdayModel,
                deathModel, marriageModel,
                divorceModel, driversLicenseModel,
                educationModel, employmentModel,
                leaveParentsModel, null,
                null, null, null, null,
                null, inOutMigration, movesModel, transportModel);




        modelContainer.registerModelUpdateListener(new UpdateCarOwnershipModelBerlinBrandenburg(dataContainer, properties, SiloUtil.provideNewRandom()));

        return modelContainer;
    }
}
