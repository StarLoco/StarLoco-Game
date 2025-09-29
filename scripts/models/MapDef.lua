-- MapDef class store data and logic for a specific map ID.
-- Most method will be called from the Java side with an Map (= map instance) as a first parameter.
---@class MapDef
---@field id number
---@field date string
---@field key string
---@field cellsData string
---@field width number
---@field height number
---@field x number
---@field y number
---@field subAreaId number
---@field capabilities number
---@field positions string
---@field npcs table<number, number[]>[] All Npcs that may appear on this map: <template,[cell,orientation]>
---@field mobGroupsCount number
---@field mobGroupsMinSize number
---@field mobGroupsMaxSize number
---@field staticGroups MobGroupDef[]
---@field allowedMobGrades table<number,number> K: MobTemplateID, V: Grade
---@field zaapCell number Only set for maps with a zaap. Value is cellId
---@field onMovementEnd table<number, fun(md:MapDef, m:Map, p:Player)>
---@field onFightInit table<number, fun(md:MapDef, m:Map,team1:Fighter[], team2:Fighter[])> K: fight type, V: Handler function
---@field onFightStart table<number, fun(md:MapDef, m:Map,team1:Fighter[], team2:Fighter[])> K: fight type, V: Handler function
---@field onFightEnd table<number, fun(md:MapDef, m:Map, winners:Fighter[], losers:Fighter[])> K: fight type, V: Handler function
---@field onObjectUse table<number, InteractiveObjectDef|fun(p:Player, skillId:number):boolean> K: cellId, V: InteractiveObjectDef or handler function
---@field animations table<number, Animation>
---@field switches table<number, fun(md:MapDef, p:Player)>
---

-- Capabilities:
-- canChallenge (0x1)
-- canAttack (0x2)
-- canSaveTeleport (0x4)
-- canUseTeleport (0x8)
-- canUseInventory (0x10)
-- canUseObject (0x20)
-- canChangeCharacter (0x40)
-- canSell (0x80)
-- canCollectTax (0x100)
-- canSetPrism (0x200)

---@type table<number, MapDef>
MAPS = {}

local MOVE_END_TELEPORT_REGISTRY = setmetatable({}, {__mode = "k"})

local function registerMoveEndTeleport(handler, mapId, cellId)
    MOVE_END_TELEPORT_REGISTRY[handler] = {mapId, cellId}
    return handler
end

local function inheritTeleportMetadata(target, sources)
    for _, handler in ipairs(sources) do
        local teleport = MOVE_END_TELEPORT_REGISTRY[handler]
        if teleport then
            MOVE_END_TELEPORT_REGISTRY[target] = teleport
            return
        end
    end
end

MapDef = {}
setmetatable(MapDef, {
    __call = function(cls, id, date, key, cellsData, width, height, x, y, subAreaId)
        local self = setmetatable({}, {
            __index = MapDef,
        })
        self.id = id
        self.date = date
        self.key = key
        self.cellsData = cellsData
        self.width = width
        self.height = height
        self.x = x
        self.y = y
        self.subAreaId = subAreaId
        self.capabilities = 0
        self.npcs = {}
        self.mobGroupsCount = 3
        self.mobGroupsMinSize = 1
        self.mobGroupsMaxSize = 8
        self.allowedMobGrades = {}
        self.positions = ""
        self.staticGroups = {}
        self.onMovementEnd = {}
        self.onFightInit = {}
        self.onFightStart = {}
        self.onFightEnd = {}
        self.onObjectUse = {}
        self.switches = {}
        self.animations = {}
        self.zaapCell = nil

        if MAPS[id] then
            error(string.format("map #%d already registered", self.id))
        end

        MAPS[id] = self
        return self
    end,
})

---@param docId number
---@param docDate string
---@return fun(p:Player, skillId:number):boolean
function onObjectUseOpenDocument(docId, docDate)
    ---@param p Player
    return function(p, skillId)
        if skillId ~= 0 then return false end

        p:openDocument(docId, docDate)
        return true
    end
end

---@return fun(p:Player, skillId:number):boolean
function onObjectUseResurrect()
    ---@param p Player
    return function(p, skillId)
        return p:resurrect()
    end
end

---@vararg fun(MapDef, Map, Player)
---@return fun(MapDef, Map, Player)
function moveEndSequence(...)
    local arg={...}
    ---@param p Player
    local handler = function(md, m, p)
        for _, fn in ipairs(arg) do
            fn(md, m, p)
        end
    end
    inheritTeleportMetadata(handler, arg)
    return handler
end


---@param mapId number
---@param cellId number
---@return fun(MapDef, Map, Player)
function moveEndTeleport(mapId, cellId)
    ---@param p Player
    local handler = function(md, m, p)
        p:teleport(mapId, cellId)
    end
    return registerMoveEndTeleport(handler, mapId, cellId)
end

---@param mapId number
---@param cellId number
---@return fun(MapDef, Map, Player)
function moveEndSetSavedPosition(mapId, cellId)
    ---@param p Player
    return function(md, m, p)
        p:setSavedPosition(mapId, cellId)
    end
end

---@param mapId number
---@param cellId number
---@return fun(MapDef, Map, Player)
function moveEndSetSavedPositionByClass(classPositions)
    ---@param p Player
    return function(md, m, p)
        local pos = classPositions[p:breed()]
        p:setSavedPosition(pos[1], pos[2])
    end
end

function fightEndTeleportWinnerPlayer(mapId, cellId)
    return function(p, isWinner, _, _)
        if not isWinner then return end
        p:teleport(mapId, cellId)
    end
end

function MapDef:tilemanTeleportCells()
    local destinations = {}
    if not self.onMovementEnd then
        return destinations
    end

    for cell, handler in pairs(self.onMovementEnd) do
        if type(cell) == "number" then
            local teleport = MOVE_END_TELEPORT_REGISTRY[handler]
            if teleport then
                destinations[cell] = {teleport[1], teleport[2]}
            end
        end
    end

    return destinations
end

---@param mapID number
---@param cellID number
---@param delayMs number
function openAndCloseAfterMillis(mapID, cellID, delayMs)
    ---@param p Player
    return function(_, _, p)
        local m = World:map(mapID)
        if m:getAnimationState(cellID) ~= AnimStates.NOT_READY  then
            -- Not closed
            return
        end

        JLogF("{} is opening door #{} for {} ms", p:name(), cellID, delayMs)
        m:setAnimationState(cellID, AnimStates.READYING)
        World:delayForMs(delayMs, function()
            m:setAnimationState(cellID, AnimStates.IN_USE)
        end)
    end
end