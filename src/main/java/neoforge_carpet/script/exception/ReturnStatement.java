package neoforge_carpet.script.exception;

import neoforge_carpet.script.value.Value;

public class ReturnStatement extends ExitStatement
{
    public ReturnStatement(Value value)
    {
        super(value);
    }
}
