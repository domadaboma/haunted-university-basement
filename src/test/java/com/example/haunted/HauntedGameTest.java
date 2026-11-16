
package com.example.haunted;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.example.haunted.config.DungeonFactory;
import com.example.haunted.engine.GameEngine;
import com.example.haunted.model.*;
import com.example.haunted.rules.*;

import com.example.haunted.events.CombatResult;
import com.example.haunted.events.MoveResult;

import com.example.haunted.model.QuestStatus;

public class HauntedGameTest {

    @Test
    void gameStartsInStairwell() {
        GameEngine game = DungeonFactory.createGame();
        assertEquals("Maintenance Stairwell", game.getCurrentRoom().getName());
        assertEquals(50, game.getPlayer().getHealth());
        assertFalse(game.isGameWon());
    }

    @Test
    void movingToConnectedRoomWorks() {
        GameEngine game = DungeonFactory.createGame();
        assertTrue(game.move(Direction.EAST).isSuccess());
        assertEquals("Abandoned Lecture Hall", game.getCurrentRoom().getName());
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"NORTH", "SOUTH", "WEST"})
    void movingWhereThereIsNoExitFails(Direction direction) {
        GameEngine game = DungeonFactory.createGame();
        assertFalse(game.move(direction).isSuccess());
        assertEquals("Maintenance Stairwell", game.getCurrentRoom().getName());
    }

    @Test
    void lockedRoomNeedsKey() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        assertFalse(game.move(Direction.NORTH).isSuccess());
        assertFalse(game.unlockRoom(Direction.NORTH).isSuccess());
        game.move(Direction.EAST);
        assertTrue(game.pickUpItem("Archive Key").isSuccess());
        game.move(Direction.WEST);
        assertTrue(game.unlockRoom(Direction.NORTH).isSuccess());
        assertTrue(game.move(Direction.NORTH).isSuccess());
        assertEquals("Exam Archive", game.getCurrentRoom().getName());
    }

    @Test
    void pickingUpMissingItemFails() {
        GameEngine game = DungeonFactory.createGame();
        assertFalse(game.pickUpItem("Missing Item").isSuccess());
    }

    @Test
    void potionHealsPlayerAndGetsUsedUp() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        assertTrue(game.pickUpItem("Coffee Potion").isSuccess());
        game.getPlayer().takeDamage(20);
        assertTrue(game.useItem("Coffee Potion").isSuccess());
        assertEquals(45, game.getPlayer().getHealth());
        assertFalse(game.getPlayer().getInventory().contains("Coffee Potion"));
        assertFalse(game.useItem("Coffee Potion").isSuccess());
    }

    @Test
    void weaponAndArmorCanBeEquipped() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        game.move(Direction.EAST);
        assertTrue(game.pickUpItem("Calculator Shield").isSuccess());
        assertTrue(game.equipItem("Calculator Shield").isSuccess());
        assertEquals(5, game.getPlayer().getDefensePower());
        game.move(Direction.NORTH);
        assertTrue(game.pickUpItem("Stapler of Justice").isSuccess());
        assertTrue(game.equipItem("Stapler of Justice").isSuccess());
        assertEquals(11, game.getPlayer().getAttackPower());
    }

    @Test
    void itemsThatAreNotEquipmentCannotBeEquipped() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        assertFalse(game.equipItem("Missing Item").isSuccess());
        game.pickUpItem("Coffee Potion");
        assertFalse(game.equipItem("Coffee Potion").isSuccess());
        assertFalse(game.useItem("Missing Item").isSuccess());
    }

    @Test
    void enteringTrappedRoomCausesDamageOnce() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        assertTrue(game.move(Direction.SOUTH).isTrapTriggered());
        assertEquals(42, game.getPlayer().getHealth());
        game.move(Direction.NORTH);
        assertFalse(game.move(Direction.SOUTH).isTrapTriggered());
        assertEquals(42, game.getPlayer().getHealth());
    }

    @Test
    void attackingMonsterDealsDamage() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        assertFalse(game.attack("Missing Monster").isSuccess());
        assertTrue(game.attack("Sleep-Deprived TA").isSuccess());
        assertEquals(12, game.getCurrentRoom()
                .findMonster("Sleep-Deprived TA").get().getHealth());
        assertEquals(46, game.getPlayer().getHealth());
    }

    @Test
    void defeatingMonsterDropsLoot() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        for (int i = 0; i < 2; i++) {
            game.attack("Sleep-Deprived TA");
        }
        assertEquals(1, game.attack("Sleep-Deprived TA")
                .getDroppedItems().size());
        assertFalse(game.getCurrentRoom()
                .findMonster("Sleep-Deprived TA").get().isAlive());
        assertTrue(game.getCurrentRoom()
                .findItem("Coffee Potion").isPresent());
        assertFalse(game.attack("Sleep-Deprived TA").isSuccess());
    }

    @ParameterizedTest
    @CsvSource({"0,50", "10,40", "50,0", "100,0", "-5,50"})
    void healthNeverGoesBelowZero(int damage, int expected) {
        Player player = new Player("Test", 50, 7, 2, new Inventory(5));
        player.takeDamage(damage);
        assertEquals(expected, player.getHealth());
    }

    @ParameterizedTest
    @CsvSource({"0,30", "10,40", "50,50", "-5,30"})
    void healingDoesNotExceedMaximum(int healing, int expected) {
        Player player = new Player("Test", 50, 7, 2, new Inventory(5));
        player.takeDamage(20);
        player.heal(healing);
        assertEquals(expected, player.getHealth());
    }

    @Test
    void inventoryHasLimitedCapacity() {
        Inventory inventory = new Inventory(1);
        assertTrue(inventory.addItem(new Key("Key One", "First key")));
        assertFalse(inventory.addItem(new Key("Key Two", "Second key")));
        assertTrue(inventory.contains("key one"));
        assertNotNull(inventory.removeItem("Key One"));
        assertNull(inventory.removeItem("Key One"));
    }

    @Test
    void damageCalculatorUsesAttackAndDefense() {
        Player player = new Player("Test", 50, 7, 2, new Inventory(5));
        Monster monster = new Monster("Ghost", 20, 6, 3, List.of());
        DamageCalculator calculator = new DamageCalculator();
        assertEquals(4, calculator.calculatePlayerDamage(player, monster));
        assertEquals(4, calculator.calculateMonsterDamage(monster, player));
    }

    @Test
    void questNeedsBothObjectives() {
        Quest quest = new Quest("Test Quest", "Test");
        assertFalse(quest.isComplete());
        quest.markGradebookRecovered();
        assertFalse(quest.isComplete());
        quest.markPhantomDefeated();
        assertTrue(quest.isComplete());
    }

    @Test
    void collectingGradebookUpdatesQuest() {
        GameEngine game = DungeonFactory.createGame();
        game.move(Direction.EAST);
        game.move(Direction.EAST);
        game.pickUpItem("Archive Key");
        game.move(Direction.WEST);
        game.unlockRoom(Direction.NORTH);
        game.move(Direction.NORTH);
        assertTrue(game.pickUpItem("Lost Gradebook").isSuccess());
        assertTrue(game.getQuest().isGradebookRecovered());
        assertFalse(game.isGameWon());
    }

    @Test
    void trapResolverDoesNotTriggerUnarmedTrap() {
        Player player = new Player("Test", 50, 7, 2, new Inventory(5));
        Trap trap = new Trap("Test Trap", TrapType.ELECTRIC, 10, false, true);
        assertFalse(new TrapResolver().resolveTrap(player, trap).isSuccess());
        assertEquals(50, player.getHealth());
    }
        
    

    @Test
    void moveResultStoresCorrectInformation() {
    	MoveResult result = new MoveResult(true, "Moved successfully", true, 8);

    	assertTrue(result.isSuccess());
    	assertEquals("Moved successfully", result.getMessage());
    	assertTrue(result.isTrapTriggered());
    	assertEquals(8, result.getTrapDamage());
    }

    @Test
    void combatResultStoresCorrectInformation() {
    	CombatResult result = new CombatResult(
    			true, "Monster defeated", 12, 4, true, List.of());

    	assertTrue(result.isSuccess());
    	assertEquals("Monster defeated", result.getMessage());
    	assertEquals(12, result.getDamageToMonster());
    	assertEquals(4, result.getDamageToPlayer());
    	assertTrue(result.isMonsterDefeated());
    	assertTrue(result.getDroppedItems().isEmpty());
    	
    }
    	

    @Test
    void playerCanMoveBackToPreviousRoom() {
    	GameEngine game = DungeonFactory.createGame();

    	assertTrue(game.move(Direction.EAST).isSuccess());
    	assertEquals("Abandoned Lecture Hall",
    			game.getCurrentRoom().getName());

    	assertTrue(game.move(Direction.WEST).isSuccess());
    	assertEquals("Maintenance Stairwell",
    			game.getCurrentRoom().getName());
    }

    @Test
    void playerCanTravelBetweenConnectedRooms() {
    	GameEngine game = DungeonFactory.createGame();

    	assertTrue(game.move(Direction.EAST).isSuccess());
    	assertTrue(game.move(Direction.EAST).isSuccess());
    	assertEquals("Lab Storage",
    			game.getCurrentRoom().getName());

    	assertTrue(game.move(Direction.WEST).isSuccess());
    	assertEquals("Abandoned Lecture Hall",
    			game.getCurrentRoom().getName());

    	assertTrue(game.move(Direction.SOUTH).isSuccess());
    	assertEquals("Broken Elevator",
    			game.getCurrentRoom().getName());

    	assertTrue(game.move(Direction.NORTH).isSuccess());
    	assertEquals("Abandoned Lecture Hall",
    			game.getCurrentRoom().getName());
    	
    }

    @Test
    void questStartsWithCorrectInformation() {
    	Quest quest = new Quest("Find Gradebook", "Recover the missing gradebook");

    	assertEquals("Find Gradebook", quest.getName());
    	assertEquals("Recover the missing gradebook", quest.getDescription());
    	assertEquals(QuestStatus.NOT_STARTED, quest.getStatus());

    	assertFalse(quest.isGradebookRecovered());
    	assertFalse(quest.isPhantomDefeated());
    	assertFalse(quest.isComplete());
    
    }

    @Test
    void questStatusChangesWhenObjectivesAreCompleted() {
    	Quest quest = new Quest("Find Gradebook", "Recover the missing gradebook");

    	quest.markGradebookRecovered();

    	assertTrue(quest.isGradebookRecovered());
    	assertFalse(quest.isPhantomDefeated());
    	assertEquals(QuestStatus.IN_PROGRESS, quest.getStatus());
    	assertFalse(quest.isComplete());

    	quest.markPhantomDefeated();

    	assertTrue(quest.isPhantomDefeated());
    	assertEquals(QuestStatus.COMPLETED, quest.getStatus());
    	assertTrue(quest.isComplete());
    	
    }


    @Test
    void bossAttackIncreasesAtHalfHealth() {
    	BossMonster boss = new BossMonster(
    			"Final Exam Phantom", 40, 10, 4, List.of(), 3);

    	assertEquals(10, boss.getCurrentAttack());

    	boss.takeDamage(19);
    	assertEquals(10, boss.getCurrentAttack());

    	boss.takeDamage(1);
    	assertEquals(13, boss.getCurrentAttack());

    	boss.takeDamage(10);
    	assertEquals(13, boss.getCurrentAttack());
    }

    @Test
    void dungeonRoomsAreConnectedCorrectly() {
    	GameEngine game = DungeonFactory.createGame();

    	Room stairwell = game.getCurrentRoom();
    	Room lectureHall = stairwell.getExit(Direction.EAST);
    	Room labStorage = lectureHall.getExit(Direction.EAST);
    	Room serverCloset = labStorage.getExit(Direction.NORTH);
    	Room deanVault = serverCloset.getExit(Direction.EAST);
    	Room examArchive = lectureHall.getExit(Direction.NORTH);
    	Room finalChamber = deanVault.getExit(Direction.NORTH);

    	assertSame(stairwell, lectureHall.getExit(Direction.WEST));
    	assertSame(labStorage, serverCloset.getExit(Direction.SOUTH));
    	assertSame(serverCloset, deanVault.getExit(Direction.SOUTH));
    	assertSame(examArchive, deanVault.getExit(Direction.WEST));
    	assertSame(deanVault, examArchive.getExit(Direction.EAST));
    	assertSame(lectureHall, examArchive.getExit(Direction.SOUTH));
    	assertSame(deanVault, finalChamber.getExit(Direction.SOUTH));
    }

    @Test
    void dungeonHasCorrectMonstersAndKeys() {
    	GameEngine game = DungeonFactory.createGame();

    	Room lectureHall = game.getCurrentRoom().getExit(Direction.EAST);
    	Room labStorage = lectureHall.getExit(Direction.EAST);
    	Room serverCloset = labStorage.getExit(Direction.NORTH);
    	Room deanVault = serverCloset.getExit(Direction.EAST);
    	Room examArchive = lectureHall.getExit(Direction.NORTH);
    	Room finalChamber = deanVault.getExit(Direction.NORTH);

    	assertTrue(serverCloset.findMonster("Spreadsheet Golem").isPresent());
    	assertTrue(examArchive.findMonster("Plagiarism Ghost").isPresent());
    	assertTrue(deanVault.findMonster("Registrar Wraith").isPresent());
    	assertTrue(finalChamber.findMonster("Final Exam Phantom").isPresent());

    	assertTrue(deanVault.findItem("Vault Key").isPresent());
    	assertTrue(finalChamber.isLocked());
    	assertEquals("Vault Key", finalChamber.getRequiredKeyName());
    	
    }

    @Test
    void roomStoresCorrectInformation() {
    	GameEngine game = DungeonFactory.createGame();

    	Room room = game.getCurrentRoom();

    	assertEquals("stairwell", room.getId());
    	assertEquals("Maintenance Stairwell", room.getName());
    	assertFalse(room.getDescription().isEmpty());

    	assertFalse(room.getExits().isEmpty());
    	assertTrue(room.getExits().containsKey(Direction.EAST));
    
    	Room lectureHall = room.getExit(Direction.EAST);

    	assertFalse(lectureHall.getItems().isEmpty());
    	assertFalse(lectureHall.getMonsters().isEmpty());
    	assertTrue(lectureHall.hasLivingMonsters());

    	
    }
}
