local operation, now, args = ARGV[1], tonumber(ARGV[2]), cjson.decode(ARGV[3])
if operation == 'erase' then
    redis.call('DEL', KEYS[1], KEYS[2])
    return cjson.encode({status='OK'})
end
local state = cjson.decode(redis.call('GET', KEYS[1]) or '{"next":0,"sessions":[]}')
local blacklist = cjson.decode(redis.call('GET', KEYS[2]) or '{}')
local sessions = state.sessions

local function ban(id, expiry)
    if expiry > now then blacklist[id] = expiry end
end
local function remove(index)
    local session = table.remove(sessions, index)
    ban(session.accessId, session.accessExpiresAt)
    ban(session.refreshId, session.refreshExpiresAt)
end
for id, expiry in pairs(blacklist) do
    if expiry <= now then blacklist[id] = nil end
end
for index = #sessions, 1, -1 do
    if sessions[index].refreshExpiresAt <= now or sessions[index].sessionExpiresAt <= now then remove(index) end
end
local function persist()
    local deadline = now
    for _, expiry in pairs(blacklist) do deadline = math.max(deadline, expiry) end
    if deadline > now then redis.call('SET', KEYS[2], cjson.encode(blacklist), 'EX', deadline-now)
    else redis.call('DEL', KEYS[2]) end
    for _, session in ipairs(sessions) do deadline = math.max(deadline, session.refreshExpiresAt) end
    if deadline > now then redis.call('SET', KEYS[1], cjson.encode(state), 'EX', deadline-now)
    else redis.call('DEL', KEYS[1]) end
end
local function result(status, fields)
    persist()
    fields = fields or {}
    fields.status = status
    return cjson.encode(fields)
end
local function find(id)
    for index, session in ipairs(sessions) do
        if session.sessionId == id then return index, session end
    end
end

if operation == 'open' then
    for index = #sessions, 1, -1 do
        if sessions[index].accountVersion ~= args.session.accountVersion then remove(index) end
    end
    while #sessions >= args.limit do remove(1) end
    state.next = state.next + 1
    args.session.sessionNumber = state.next
    table.insert(sessions, args.session)
    return result('OK', {session=args.session})
end
if operation == 'list' then return result('OK', {sessions=sessions}) end
if operation == 'revoke' then
    local index = find(args.sessionId)
    if not index then return result('SESSION_NOT_FOUND') end
    remove(index)
    return result('OK')
end
local token = args.token
local index, session = find(token.sessionId)
if blacklist[token.tokenId] or not session then return result('TOKEN_REVOKED') end
local expected = token.kind == 'ACCESS' and session.accessId or session.refreshId
if expected ~= token.tokenId or session.sessionNumber ~= token.sessionNumber
        or session.accountVersion ~= token.accountVersion then return result('TOKEN_REVOKED') end
if operation == 'validate' then return result('OK') end
if operation == 'rotate' then
    if token.kind ~= 'REFRESH' then return result('INVALID_TOKEN') end
    if now < session.renewAt then return result('RENEWAL_NOT_DUE') end
    ban(session.accessId, session.accessExpiresAt)
    ban(session.refreshId, session.refreshExpiresAt)
    local replacement = args.session
    replacement.sessionNumber = session.sessionNumber
    replacement.startedAt = session.startedAt
    replacement.sessionExpiresAt = session.sessionExpiresAt
    sessions[index] = replacement
    return result('OK', {session=replacement})
end
return result('INVALID_REQUEST')
