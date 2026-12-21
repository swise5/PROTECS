package uk.ac.ucl.protecs.sim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

import sim.engine.SimState;
import sim.engine.Steppable;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.CholeraDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.CoronavirusDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.DummyInfectiousDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.DummyNonCommunicableDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.DummyWaterborneDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseProgression.HIVDiseaseProgressionFramework;
import uk.ac.ucl.protecs.behaviours.diseaseSpread.DummyNCDOnset;
import uk.ac.ucl.protecs.objects.diseases.Cholera;
import uk.ac.ucl.protecs.objects.diseases.CoronavirusInfection;
import uk.ac.ucl.protecs.objects.diseases.Disease.DISEASESTAGE;
import uk.ac.ucl.protecs.objects.diseases.DummyInfectiousDisease;
import uk.ac.ucl.protecs.objects.diseases.DummyNonCommunicableDisease;
import uk.ac.ucl.protecs.objects.diseases.DummyWaterborneDisease;
import uk.ac.ucl.protecs.objects.diseases.HIV;
import uk.ac.ucl.protecs.objects.hosts.Person;
import uk.ac.ucl.protecs.objects.locations.Location;
import uk.ac.ucl.protecs.sim.WorldBankCovid19Sim.DISEASE;

public class loadInfectionsInHumans implements Steppable{
	WorldBankCovid19Sim world;
	boolean usingDummyNCD = false;
	DISEASE disease;
	public loadInfectionsInHumans(WorldBankCovid19Sim myWorld, DISEASE disease) {
		this.world = myWorld;
		this.disease = disease;
	}
	
	@Override
	public void step(SimState arg0) {
		// get this event's associated infections
		HashMap<Location, Integer> diseaseToSeed = world.params.lineList.get(this.disease);
		// iterate over the locations
		for(Location l: diseaseToSeed.keySet()){
			// determine when these cases should be seeded
			int infection_start_date = world.params.diseaseStartDate.get(this.disease);
			int ticks_to_start_date = infection_start_date * world.params.ticks_per_day;
			double currentTime = world.schedule.getTime();
			// check if these cases should start later
			if (ticks_to_start_date > currentTime) {
				// infections should be created later, pass and reschedule this
				world.schedule.scheduleOnce(ticks_to_start_date, this);
			}
			else {
				// activate this location
				l.setActive(true);
				
				// number of people to infect
				int countInfections = diseaseToSeed.get(l) * world.params.lineListWeightingFactor;
				
				// list of infected people
				HashSet <Person> newlyInfected = new HashSet <Person> ();
				
				// number of people present
				ArrayList <Person> peopleHere = world.personsToAdminBoundary.get(l);
				int numPeopleHere = peopleHere.size();//l.getPeople().size();
				if(numPeopleHere == 0){ // if there is no one there, don't continue
					System.out.println("WARNING: attempting to initialise infection in Location " + l.getId() + " but there are no People present. Continuing without successful infection...");
					continue;
				}
		
				int collisions = 100; // to escape while loop in case of troubles
				

				// infect until you have met the target number of infections
				while(newlyInfected.size() < countInfections && collisions > 0){
					Person p = peopleHere.get(world.random.nextInt(numPeopleHere));
						
					// check for duplicates!
					if(newlyInfected.contains(p)){
						collisions--;
						continue;
					}
					else // otherwise record that we're infecting this person
						newlyInfected.add(p);
						
					// create new infection
					switch (disease) {
					case COVID:{
						if (world.covidInfectiousFramework == null) {
							world.covidInfectiousFramework = new CoronavirusDiseaseProgressionFramework(world);
						}
						if (world.covidInfectiousFramework.covid_infection_age_params == null) {
							world.covidInfectiousFramework.load_infection_params(world.params.dataDir  + world.params.infection_transition_params_filename);
						}
						CoronavirusInfection inf = new CoronavirusInfection(p, null, world.covidInfectiousFramework.getInfectedEntryPoint(l), world, infection_start_date);						
						if (inf.getBehaviourName().equals("asymptomatic")) {
							inf.setDiseaseStage(DISEASESTAGE.ASYMPTOMATIC);
							inf.setInfectionActive(true);
						}
						else {
							inf.setDiseaseStage(DISEASESTAGE.MILD);
							inf.setInfectionActive(true);
						}
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						break;
					}
					case DUMMY_NCD:{
						if (world.dummyNCDFramework == null) {
							world.dummyNCDFramework = new DummyNonCommunicableDiseaseProgressionFramework(world);
							}
						DummyNonCommunicableDisease inf = new DummyNonCommunicableDisease(p, p, world.dummyNCDFramework.getStandardEntryPoint(), world, infection_start_date);			
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						usingDummyNCD = true;
						break;
					}
					case DUMMY_INFECTIOUS:{
						if (world.dummyInfectiousFramework == null) {
							world.dummyInfectiousFramework = new DummyInfectiousDiseaseProgressionFramework(world);
						}
						DummyInfectiousDisease inf = new DummyInfectiousDisease(p, null, world.dummyInfectiousFramework.getStandardEntryPoint(), world, infection_start_date);			
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						break;
					}
					case DUMMY_WATERBORNE:{
						if (world.dummyWaterborneFramework == null) {
							world.dummyWaterborneFramework = new DummyWaterborneDiseaseProgressionFramework(world);
							}
						DummyWaterborneDisease inf = new DummyWaterborneDisease(p, null, world.dummyWaterborneFramework.getStandardEntryPoint(), world, infection_start_date);			
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						break;
					}
					case CHOLERA:{
						if (world.choleraFramework == null) {
							world.choleraFramework = new CholeraDiseaseProgressionFramework(world);
							}
						Cholera inf = new Cholera(p, null, world.choleraFramework.getStandardEntryPoint(), world, infection_start_date);
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						break;
						}
					case HIV:{
						if (world.hivFramework == null) {
							world.hivFramework = new HIVDiseaseProgressionFramework(world);
							}
						HIV inf = new HIV(p, null, world.hivFramework.getStandardEntryPoint(), world, infection_start_date);
						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
						break;
					}
						default:
							break;
						}
						
					}
				if (usingDummyNCD) {
					DummyNCDOnset myDummyNCD = new DummyNCDOnset(world);
					world.schedule.scheduleRepeating(myDummyNCD, world.param_schedule_infecting, world.params.ticks_per_month);
				}
			}
		}
	}
	static void createInfectiousFrameworks(WorldBankCovid19Sim world) {
		for (DISEASE disease: DISEASE.values()) {
			HashMap<Location, Integer> diseaseToSeed = world.params.lineList.get(disease);
			if (!diseaseToSeed.isEmpty()) {
				switch (disease) {
					case COVID:{
						if (world.covidInfectiousFramework == null) {
							world.covidInfectiousFramework = new CoronavirusDiseaseProgressionFramework(world);
						}
						break;
					}
					case DUMMY_NCD:{
						if (world.dummyNCDFramework == null) {
							world.dummyNCDFramework = new DummyNonCommunicableDiseaseProgressionFramework(world);
							}
						break;
					}
					case DUMMY_INFECTIOUS:{
						if (world.dummyInfectiousFramework == null) {
							world.dummyInfectiousFramework = new DummyInfectiousDiseaseProgressionFramework(world);
						}
						break;
					}
					case DUMMY_WATERBORNE:{
						if (world.dummyWaterborneFramework == null) {
							world.dummyWaterborneFramework = new DummyWaterborneDiseaseProgressionFramework(world);
						}	
						break;
					}
					case CHOLERA:{
						if (world.choleraFramework == null) {
							world.choleraFramework = new CholeraDiseaseProgressionFramework(world);
							}
						break;
					}
					case HIV:{
						if (world.hivFramework == null) {
							world.hivFramework = new HIVDiseaseProgressionFramework(world);
							}
						break;
					}
					default:
						break;
					}
			}
		}
	}
	
}
//	
//	static void seed_infections_in_humans(WorldBankCovid19Sim world) {
//		boolean usingDummyNCD = false;
//			
//		for (DISEASE d: DISEASE.values()) {
//			HashMap<Location, Integer> diseaseToSeed = world.params.lineList.get(d);
//			for(Location l: diseaseToSeed.keySet()){
//				
//				// activate this location
//				l.setActive(true);
//				
//				// number of people to infect
//				int countInfections = diseaseToSeed.get(l) * world.params.lineListWeightingFactor;
//				
//				// list of infected people
//				HashSet <Person> newlyInfected = new HashSet <Person> ();
//				
//				// number of people present
//				ArrayList <Person> peopleHere = world.personsToAdminBoundary.get(l);
//				int numPeopleHere = peopleHere.size();//l.getPeople().size();
//				if(numPeopleHere == 0){ // if there is no one there, don't continue
//					System.out.println("WARNING: attempting to initialise infection in Location " + l.getId() + " but there are no People present. Continuing without successful infection...");
//					continue;
//				}
//		
//				// get the day to begin disease modelling interactions
//				int infection_start_date = world.params.diseaseStartDate.get(d);
//				int ticks_to_start_date = infection_start_date * world.params.ticks_per_day;
//				
//				// schedule people here
//				//for(Person p: peopleHere)
//				//	schedule.scheduleRepeating(0, p);
//					
//				int collisions = 100; // to escape while loop in case of troubles
//				
//				// infect until you have met the target number of infections
//				while(newlyInfected.size() < countInfections && collisions > 0){
//					Person p = peopleHere.get(world.random.nextInt(numPeopleHere));
//						
//					// check for duplicates!
//					if(newlyInfected.contains(p)){
//						collisions--;
//						continue;
//					}
//					else // otherwise record that we're infecting this person
//						newlyInfected.add(p);
//						
//					// create new infection
//					switch (d) {
//					case COVID:{
//						if (world.covidInfectiousFramework == null) {
//							world.covidInfectiousFramework = new CoronavirusDiseaseProgressionFramework(world);
//						}
//						if (world.covidInfectiousFramework.covid_infection_age_params == null) {
//							world.covidInfectiousFramework.load_infection_params(world.params.dataDir  + world.params.infection_transition_params_filename);
//						}
//						CoronavirusInfection inf = new CoronavirusInfection(p, null, world.covidInfectiousFramework.getInfectedEntryPoint(l), world, infection_start_date);						
//						if (inf.getBehaviourName().equals("asymptomatic")) {
//							inf.setDiseaseStage(DISEASESTAGE.ASYMPTOMATIC);
//							inf.setInfectionActive(true);
//						}
//						else {
//							inf.setDiseaseStage(DISEASESTAGE.MILD);
//							inf.setInfectionActive(true);
//						}
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						break;
//					}
//					case DUMMY_NCD:{
//						if (world.dummyNCDFramework == null) {
//							world.dummyNCDFramework = new DummyNonCommunicableDiseaseProgressionFramework(world);
//							}
//						DummyNonCommunicableDisease inf = new DummyNonCommunicableDisease(p, p, world.dummyNCDFramework.getStandardEntryPoint(), world, infection_start_date);			
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						usingDummyNCD = true;
//						break;
//					}
//					case DUMMY_INFECTIOUS:{
//						if (world.dummyInfectiousFramework == null) {
//							world.dummyInfectiousFramework = new DummyInfectiousDiseaseProgressionFramework(world);
//						}
//						DummyInfectiousDisease inf = new DummyInfectiousDisease(p, null, world.dummyInfectiousFramework.getStandardEntryPoint(), world, infection_start_date);			
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						break;
//					}
//					case DUMMY_WATERBORNE:{
//						if (world.dummyWaterborneFramework == null) {
//							world.dummyWaterborneFramework = new DummyWaterborneDiseaseProgressionFramework(world);
//							}
//						DummyWaterborneDisease inf = new DummyWaterborneDisease(p, null, world.dummyWaterborneFramework.getStandardEntryPoint(), world, infection_start_date);			
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						break;
//					}
//					case CHOLERA:{
//						if (world.choleraFramework == null) {
//							world.choleraFramework = new CholeraDiseaseProgressionFramework(world);
//							}
//						Cholera inf = new Cholera(p, null, world.choleraFramework.getStandardEntryPoint(), world, infection_start_date);
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						break;
//						}
//					case HIV:{
//						if (world.hivFramework == null) {
//							world.hivFramework = new HIVDiseaseProgressionFramework(world);
//							}
//						HIV inf = new HIV(p, null, world.hivFramework.getStandardEntryPoint(), world, infection_start_date);
//						world.schedule.scheduleOnce(ticks_to_start_date + 1, world.param_schedule_infecting, inf);
//						break;
//					}
//						default:
//							break;
//						}
//						
//					}
//							
//			}
//			}
//			if (usingDummyNCD) {
//				DummyNCDOnset myDummyNCD = new DummyNCDOnset(world);
//				world.schedule.scheduleRepeating(myDummyNCD, world.param_schedule_infecting, world.params.ticks_per_month);
//			}
//			
//		}


