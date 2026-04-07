box.cfg{
    listen = 3301
}

local s = box.schema.space.create('kv', { if_not_exists = true })
s:format({
    { name = 'key', type = 'string' },
    { name = 'value', type = 'varbinary', is_nullable = true },
})
s:create_index('primary', {
    parts = { { field = 'key', type = 'string' } },
    if_not_exists = true
})

box.schema.user.create('app', { password = 'app123', if_not_exists = true })
box.schema.user.grant('app', 'read,write', 'space', 'kv', { if_not_exists = true })
box.schema.user.grant('app', 'execute', 'universe', nil, { if_not_exists = true })

print('kv space is ready')
print('app user is ready: app')